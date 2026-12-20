package com.example.rabbitmq

import io.github.jsenml.SenmlPack
import io.github.jsenml.SenmlRecord
import io.github.jsenml.cbor.SenmlCbor
import io.github.jsenml.cbor.SenmlCborCodec
import io.github.jsenml.json.SenmlJson
import io.github.jsenml.json.SenmlJsonCodec
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import org.slf4j.LoggerFactory
import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageBuilder
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.QueueBuilder
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.amqp.rabbit.core.RabbitOperations
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

fun main(args: Array<String>) {
  runApplication<RabbitApplication>(*args)
}

/**
 * Example application exchanging SenML packs over RabbitMQ, in SenML JSON and CBOR.
 *
 * Messages carry raw bytes. A scheduler publishes a pack every 5 seconds, alternating the formats.
 * The publisher converts a pack to the format named by the content type of the message, and the
 * listener reads the pack in the format named by it.
 */
@SpringBootApplication //
class RabbitApplication

/** Names of the RabbitMQ topology declared by [RabbitConfiguration]. */
object Topology {
  const val EXCHANGE = "measurements"
  const val ROUTING_KEY = "pack"
  const val QUEUE = "measurements.queue"

  const val AUDIT_ROUTING_KEY = "audit"
  const val AUDIT_QUEUE = "measurements.audit.queue"

  const val DEAD_LETTER_EXCHANGE = "measurements.dlx"
  const val DEAD_LETTER_QUEUE = "measurements.dlq"
}

/**
 * Declares the exchange, the queue of packs and the dead letter queue, which receives packs
 * rejected after the retries configured in `application.yml`.
 */
@Configuration
class RabbitConfiguration {

  @Bean fun measurementsExchange() = DirectExchange(Topology.EXCHANGE)

  @Bean
  fun measurementsQueue(): Queue =
      QueueBuilder.durable(Topology.QUEUE)
          .deadLetterExchange(Topology.DEAD_LETTER_EXCHANGE)
          .deadLetterRoutingKey(Topology.DEAD_LETTER_QUEUE)
          .build()

  @Bean
  fun measurementsBinding(): Binding =
      BindingBuilder.bind(measurementsQueue()).to(measurementsExchange()).with(Topology.ROUTING_KEY)

  @Bean fun auditQueue(): Queue = QueueBuilder.durable(Topology.AUDIT_QUEUE).build()

  @Bean
  fun auditBinding(): Binding =
      BindingBuilder.bind(auditQueue()).to(measurementsExchange()).with(Topology.AUDIT_ROUTING_KEY)

  @Bean fun deadLetterExchange() = DirectExchange(Topology.DEAD_LETTER_EXCHANGE)

  @Bean fun deadLetterQueue(): Queue = QueueBuilder.durable(Topology.DEAD_LETTER_QUEUE).build()

  @Bean
  fun deadLetterBinding(): Binding =
      BindingBuilder.bind(deadLetterQueue())
          .to(deadLetterExchange())
          .with(Topology.DEAD_LETTER_QUEUE)
}

/** Codecs of both formats, with the backend discovered on the classpath. */
@Configuration
class SenmlConfiguration {

  @Bean fun senmlJsonCodec(): SenmlJsonCodec = SenmlJson.jsonCodec()

  @Bean fun senmlCborCodec(): SenmlCborCodec = SenmlCbor.cborCodec()
}

/** In-memory store of resolved records of all received packs, whatever their format. */
@Component
class MeasurementStore {

  private val records = mutableListOf<SenmlRecord>()

  /** Stores records of a pack, throwing `SenmlViolationException` if it breaks SenML rules. */
  @Synchronized
  fun add(pack: SenmlPack) {
    records += pack.resolve()
  }

  @Synchronized //
  fun all(): SenmlPack = SenmlPack.of(records)

  @Synchronized //
  fun clear() = records.clear()
}

/** Sends packs to the measurements exchange, converted to the format of the content type. */
@Component
class MeasurementPublisher(
    private val rabbit: RabbitOperations,
    private val json: SenmlJsonCodec,
    private val cbor: SenmlCborCodec,
) {

  fun publish(pack: SenmlPack, contentType: String) {
    val payload =
        when (contentType) {
          SenmlCborCodec.MEDIA_TYPE -> cbor.encode(pack)
          SenmlJsonCodec.MEDIA_TYPE -> json.encodeToBytes(pack)
          else -> throw IllegalArgumentException("Unsupported content type: $contentType")
        }
    val message = MessageBuilder.withBody(payload).setContentType(contentType).build()
    rabbit.send(Topology.EXCHANGE, Topology.ROUTING_KEY, message)
  }
}

/**
 * Publishes a pack of a random measurement every 5 seconds, alternating SenML JSON and CBOR.
 * Disabled with `example.scheduler.enabled=false`.
 */
@Component
@EnableScheduling
@ConditionalOnProperty("example.scheduler.enabled", matchIfMissing = true)
class MeasurementScheduler(private val publisher: MeasurementPublisher) {

  private val log = LoggerFactory.getLogger(javaClass)
  private val counter = AtomicInteger()

  @Scheduled(fixedRate = 5, timeUnit = TimeUnit.SECONDS)
  fun publish() {
    val contentType =
        if (counter.getAndIncrement() % 2 == 0) SenmlJsonCodec.MEDIA_TYPE
        else SenmlCborCodec.MEDIA_TYPE
    val pack =
        SenmlPack.of(
            SenmlRecord.builder()
                .baseName("urn:dev:example:")
                .baseTime(Instant.now().epochSecond)
                .name("temp")
                .unit("Cel")
                .value(20 + Random.nextDouble() * 5)
                .build(),
        )
    log.info("Publishing {} records as {}", pack.size(), contentType)
    publisher.publish(pack, contentType)
  }
}

/** Audit event, published as JSON after each received pack. */
data class AuditEvent(val packsCount: Int, val recordsCount: Int)

/** Totals of all audit events received so far. */
data class AuditTotals(val packs: Int, val records: Int)

/** Counts packs and records of all audit events, which is done apart from receiving the packs. */
@Component
class AuditStats {

  private var packs = 0
  private var records = 0

  @Synchronized
  fun add(event: AuditEvent) {
    packs += event.packsCount
    records += event.recordsCount
  }

  @Synchronized //
  fun totals() = AuditTotals(packs, records)

  @Synchronized
  fun clear() {
    packs = 0
    records = 0
  }
}

/** Sends an audit event about each received pack to the audit queue. */
@Component
class AuditPublisher(private val rabbit: RabbitOperations, private val jsonMapper: JsonMapper) {

  fun publish(event: AuditEvent) {
    val message =
        MessageBuilder.withBody(jsonMapper.writeValueAsBytes(event))
            .setContentType(MessageProperties.CONTENT_TYPE_JSON)
            .build()
    rabbit.send(Topology.EXCHANGE, Topology.AUDIT_ROUTING_KEY, message)
  }
}

/** Counts audit events from the audit queue. */
@Component
class AuditListener(private val stats: AuditStats, private val jsonMapper: JsonMapper) {

  @RabbitListener(queues = [Topology.AUDIT_QUEUE])
  fun onAudit(message: Message) =
      stats.add(jsonMapper.readValue(message.body, AuditEvent::class.java))
}

/**
 * Receives packs from the measurements queue, reads them in the format named by the content type of
 * the message, SenML CBOR or else SenML JSON, and stores their resolved records. A message that is
 * not a SenML pack, or a pack breaking SenML rules, fails the listener, is retried and rejected to
 * the dead letter queue.
 */
@Component
class MeasurementListener(
    private val store: MeasurementStore,
    private val audit: AuditPublisher,
    private val json: SenmlJsonCodec,
    private val cbor: SenmlCborCodec,
) {

  private val log = LoggerFactory.getLogger(javaClass)

  @RabbitListener(queues = [Topology.QUEUE])
  fun onPack(message: Message) {
    val pack =
        if (message.messageProperties.contentType == SenmlCborCodec.MEDIA_TYPE) {
          cbor.decode(message.body)
        } else {
          json.decode(message.body)
        }
    log.info("Received {} records", pack.size())
    store.add(pack)
    audit.publish(AuditEvent(packsCount = 1, recordsCount = pack.size()))
  }
}
