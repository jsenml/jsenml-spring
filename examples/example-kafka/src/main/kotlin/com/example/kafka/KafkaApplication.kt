package com.example.kafka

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
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.TopicPartition
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaOperations
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.util.backoff.FixedBackOff
import tools.jackson.databind.json.JsonMapper

fun main(args: Array<String>) {
  runApplication<KafkaApplication>(*args)
}

/**
 * Example application exchanging SenML packs over Kafka, in SenML JSON and CBOR.
 *
 * Kafka moves raw bytes, see `application.yml`. A scheduler publishes a pack every 5 seconds,
 * alternating the formats. The publisher converts a pack to the format named by the `contentType`
 * header of the record, and the listener reads the pack in the format named by the header.
 */
@SpringBootApplication //
class KafkaApplication

/** Names of the Kafka topics declared by [KafkaConfiguration]. */
object Topics {
  const val MEASUREMENTS = "measurements"
  const val AUDIT = "measurements.audit"
  const val DEAD_LETTER = "measurements.DLT"
}

/** Header of records of packs, with the media type of their format. */
const val CONTENT_TYPE_HEADER = "contentType"

/**
 * Declares the topics: of packs, of audit events and the dead letter topic, and the error handler
 * of listeners, which tries a record 3 times, then publishes it to the dead letter topic.
 */
@Configuration
class KafkaConfiguration {

  @Bean
  fun measurementsTopic(): NewTopic = TopicBuilder.name(Topics.MEASUREMENTS).partitions(3).build()

  @Bean fun auditTopic(): NewTopic = TopicBuilder.name(Topics.AUDIT).partitions(3).build()

  /** The recoverer publishes to the partition of the failed record, so there must be as many. */
  @Bean
  fun deadLetterTopic(): NewTopic = TopicBuilder.name(Topics.DEAD_LETTER).partitions(3).build()

  /** Retries a failed record twice more, so it is tried 3 times. Spring Boot applies it. */
  @Bean
  fun errorHandler(kafka: KafkaOperations<String, ByteArray>) =
      DefaultErrorHandler(
          DeadLetterPublishingRecoverer(kafka) { record, _ ->
            TopicPartition(Topics.DEAD_LETTER, record.partition())
          },
          FixedBackOff(200, 2),
      )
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

/** Sends packs to the measurements topic, converted to the format of the content type. */
@Component
class MeasurementPublisher(
    private val kafka: KafkaOperations<String, ByteArray>,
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
    val record = ProducerRecord<String, ByteArray>(Topics.MEASUREMENTS, payload)
    record.headers().add(CONTENT_TYPE_HEADER, contentType.toByteArray())
    kafka.send(record).get()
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

/** Sends an audit event about each received pack to the audit topic. */
@Component
class AuditPublisher(
    private val kafka: KafkaOperations<String, ByteArray>,
    private val jsonMapper: JsonMapper,
) {

  fun publish(event: AuditEvent) {
    kafka.send(Topics.AUDIT, jsonMapper.writeValueAsBytes(event)).get()
  }
}

/** Counts audit events from the audit topic. */
@Component
class AuditListener(private val stats: AuditStats, private val jsonMapper: JsonMapper) {

  @KafkaListener(topics = [Topics.AUDIT])
  fun onAudit(record: ConsumerRecord<String, ByteArray>) =
      stats.add(jsonMapper.readValue(record.value(), AuditEvent::class.java))
}

/**
 * Receives packs from the measurements topic, reads them in the format named by the `contentType`
 * header, SenML CBOR or else SenML JSON, and stores their resolved records. A record that is not a
 * SenML pack, or a pack breaking SenML rules, fails the listener, is retried and published to the
 * dead letter topic.
 */
@Component
class MeasurementListener(
    private val store: MeasurementStore,
    private val audit: AuditPublisher,
    private val json: SenmlJsonCodec,
    private val cbor: SenmlCborCodec,
) {

  private val log = LoggerFactory.getLogger(javaClass)

  @KafkaListener(topics = [Topics.MEASUREMENTS])
  fun onPack(record: ConsumerRecord<String, ByteArray>) {
    val contentType = record.headers().lastHeader(CONTENT_TYPE_HEADER)?.value()?.decodeToString()
    val pack =
        if (contentType == SenmlCborCodec.MEDIA_TYPE) {
          cbor.decode(record.value())
        } else {
          json.decode(record.value())
        }
    log.info("Received {} records", pack.size())
    store.add(pack)
    audit.publish(AuditEvent(packsCount = 1, recordsCount = pack.size()))
  }
}
