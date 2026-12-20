package com.example.kafka

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.kafka.KafkaContainer

/** Starts the broker of `docker-compose.yaml` for tests and points the application to it. */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

  @Bean @ServiceConnection fun kafka() = KafkaContainer("apache/kafka:4.3.1")
}
