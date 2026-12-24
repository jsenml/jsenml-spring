package com.example.rabbitmq

import io.github.jsenml.SenmlPack
import io.github.jsenml.SenmlRecord
import io.github.jsenml.cbor.SenmlCbor
import io.github.jsenml.cbor.SenmlCborCodec
import io.github.jsenml.json.SenmlJson
import io.github.jsenml.json.SenmlJsonCodec
import java.time.Duration
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.BeforeEach
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.amqp.rabbit.core.RabbitAdmin
import org.springframework.amqp.rabbit.core.RabbitOperations
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean

@SpringBootTest(properties = ["example.scheduler.enabled=false"])
@Import(TestcontainersConfiguration::class)
class RabbitApplicationTest(
    @Autowired private val publisher: MeasurementPublisher,
    @Autowired private val store: MeasurementStore,
    @Autowired private val auditStats: AuditStats,
    @Autowired private val rabbit: RabbitOperations,
    @Autowired private val rabbitAdmin: RabbitAdmin,
) {

  /** Spied to count how many times the listener tried to read a message. */
  @MockitoSpyBean //
  private lateinit var jsonCodec: SenmlJsonCodec

  @MockitoSpyBean //
  private lateinit var cborCodec: SenmlCborCodec

  @BeforeEach
  fun reset() {
    rabbitAdmin.purgeQueue(Topology.QUEUE)
    rabbitAdmin.purgeQueue(Topology.DEAD_LETTER_QUEUE)
    store.clear()
    auditStats.clear()
    Mockito.clearInvocations(jsonCodec, cborCodec)
  }

  @Test
  fun `given a pack when publishing it as json then the listener stores its resolved records`() {
    val pack = temperaturePack(baseTime = 1700000000, value = 21.5)

    publisher.publish(pack, JSON)

    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(pack.resolve(), store.all())
    }
  }

  @Test
  fun `given a pack when publishing it as cbor then the listener stores its resolved records`() {
    val pack = temperaturePack(baseTime = 1700000000, value = 21.5)

    publisher.publish(pack, CBOR)

    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(pack.resolve(), store.all())
    }
  }

  @Test
  fun `given packs in both formats when publishing them then the listener stores all records in order`() {
    val packs =
        listOf(
            temperaturePack(baseTime = 1700000000, value = 21.5),
            temperaturePack(baseTime = 1700000060, value = 21.9),
            temperaturePack(baseTime = 1700000120, value = 22.4),
            temperaturePack(baseTime = 1700000180, value = 22.8),
        )

    packs.forEachIndexed { i, pack ->
      publisher.publish(pack, if (i % 2 == 0) JSON else CBOR)
    }

    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(packs.flatMap { it.resolve().records }, store.all().records)
    }
    assertNull(deadLetters())
  }

  @Test
  fun `given packs when publishing them then audit events are counted apart from the packs`() {
    val packs =
        listOf(
            temperaturePack(baseTime = 1700000000, value = 21.5),
            SenmlPack.of(
                SenmlRecord.builder()
                    .baseName("urn:dev:example:")
                    .baseTime(1700000060)
                    .name("temp")
                    .unit("Cel")
                    .value(21.9)
                    .build(),
                SenmlRecord.builder()
                    .baseName("urn:dev:example:")
                    .baseTime(1700000060)
                    .name("humidity")
                    .unit("%RH")
                    .value(40)
                    .build(),
            ),
            temperaturePack(baseTime = 1700000120, value = 22.4),
        )

    packs.forEachIndexed { i, pack ->
      publisher.publish(pack, if (i % 2 == 0) JSON else CBOR)
    }

    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(AuditTotals(packs = 3, records = 4), auditStats.totals())
    }
  }

  @ParameterizedTest
  @ValueSource(strings = ["application/senml+json", "application/senml+cbor", "text/plain"])
  fun `given garbage when publishing it then the message is rejected to the dead letter queue after 3 attempts`(
      contentType: String,
  ) {
    val garbage = "definitely not SenML".toByteArray()

    rabbit.convertAndSend(Topology.EXCHANGE, Topology.ROUTING_KEY, garbage) {
      it.messageProperties.contentType = contentType
      it
    }

    await().atMost(TIMEOUT).untilAsserted {
      val rejected = deadLetters()
      assertNotNull(rejected)
      assertContentEquals(garbage, rejected.body)
    }
    assertTrue(store.all().records.isEmpty())
    assertEquals(3, attempts())
  }

  @Test
  fun `given a pack breaking senml rules when publishing it then the message is rejected after 3 attempts`() {
    val invalid = SenmlPack.of(SenmlRecord.builder().value(1).build())

    publisher.publish(invalid, JSON)

    await().atMost(TIMEOUT).untilAsserted { assertNotNull(deadLetters()) }
    assertTrue(store.all().records.isEmpty())
    assertEquals(3, attempts())
  }

  private fun deadLetters() = rabbit.receive(Topology.DEAD_LETTER_QUEUE)

  private fun attempts() =
      listOf(jsonCodec, cborCodec)
          .flatMap { Mockito.mockingDetails(it).invocations }
          .count {
            it.method.name == "decode" && it.method.parameterTypes[0] == ByteArray::class.java
          }

  private fun temperaturePack(baseTime: Long, value: Double): SenmlPack =
      SenmlPack.of(
          SenmlRecord.builder()
              .baseName("urn:dev:example:")
              .baseTime(baseTime)
              .name("temp")
              .unit("Cel")
              .value(value)
              .build(),
      )

  private companion object {
    const val JSON = SenmlJson.MEDIA_TYPE
    const val CBOR = SenmlCbor.MEDIA_TYPE
    val TIMEOUT: Duration = Duration.ofSeconds(15)
  }
}
