package com.example.kafka

import io.github.jsenml.SenmlPack
import io.github.jsenml.SenmlRecord
import io.github.jsenml.cbor.SenmlCbor
import io.github.jsenml.cbor.SenmlCborCodec
import io.github.jsenml.json.SenmlJson
import io.github.jsenml.json.SenmlJsonCodec
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.producer.ProducerRecord
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.BeforeEach
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.core.KafkaOperations
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean

@SpringBootTest(properties = ["example.scheduler.enabled=false"])
@Import(
    TestcontainersConfiguration::class,
    KafkaApplicationTest.DeadLetterCollectorConfiguration::class,
)
class KafkaApplicationTest(
    @Autowired private val publisher: MeasurementPublisher,
    @Autowired private val store: MeasurementStore,
    @Autowired private val auditStats: AuditStats,
    @Autowired private val kafka: KafkaOperations<String, ByteArray>,
    @Autowired private val deadLetters: DeadLetterCollector,
) {

  /** Spied to count how many times the listener tried to read a record. */
  @MockitoSpyBean //
  private lateinit var jsonCodec: SenmlJsonCodec

  @MockitoSpyBean //
  private lateinit var cborCodec: SenmlCborCodec

  @BeforeEach
  fun reset() {
    store.clear()
    auditStats.clear()
    deadLetters.clear()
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
  fun `given packs in both formats when publishing them then the listener stores all records`() {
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

    // The topic has several partitions, so the order of records of different packs is not kept.
    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(
          packs.flatMap { it.resolve().records }.groupingBy { it }.eachCount(),
          store.all().records.groupingBy { it }.eachCount(),
      )
    }
    assertTrue(deadLetters.all().isEmpty())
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
  fun `given garbage when publishing it then the record is published to the dead letter topic after 3 attempts`(
      contentType: String,
  ) {
    val garbage = "definitely not SenML ${UUID.randomUUID()}".toByteArray()
    val record = ProducerRecord<String, ByteArray>(Topics.MEASUREMENTS, null, garbage)
    record.headers().add(CONTENT_TYPE_HEADER, contentType.toByteArray())

    kafka.send(record).get()

    await().atMost(TIMEOUT).untilAsserted {
      assertEquals(listOf(garbage.toList()), deadLetters.all().map { it.value().toList() })
    }
    assertTrue(store.all().records.isEmpty())
    assertEquals(3, attempts())
  }

  @Test
  fun `given a pack breaking senml rules when publishing it then the record is published to the dead letter topic after 3 attempts`() {
    val invalid = SenmlPack.of(SenmlRecord.builder().value(1).build())

    publisher.publish(invalid, JSON)

    await().atMost(TIMEOUT).untilAsserted { assertEquals(1, deadLetters.all().size) }
    assertTrue(store.all().records.isEmpty())
    assertEquals(3, attempts())
  }

  private fun attempts() =
      listOf(jsonCodec, cborCodec)
          .flatMap { Mockito.mockingDetails(it).invocations }
          .count {
            it.method.name == "decode" && it.method.parameterTypes[0] == ByteArray::class.java
          }

  /** Collects records published to the dead letter topic. */
  class DeadLetterCollector {

    private val records = CopyOnWriteArrayList<ConsumerRecord<String, ByteArray>>()

    @KafkaListener(
        topics = [Topics.DEAD_LETTER],
        groupId = "dead-letter-collector",
    )
    fun collect(record: ConsumerRecord<String, ByteArray>) {
      records += record
    }

    fun all(): List<ConsumerRecord<String, ByteArray>> = records.toList()

    fun clear() = records.clear()
  }

  @TestConfiguration(proxyBeanMethods = false)
  class DeadLetterCollectorConfiguration {

    @Bean fun deadLetterCollector() = DeadLetterCollector()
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
    val TIMEOUT: Duration = Duration.ofSeconds(30)
  }
}
