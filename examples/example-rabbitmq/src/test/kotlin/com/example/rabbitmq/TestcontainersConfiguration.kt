package com.example.rabbitmq

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.rabbitmq.RabbitMQContainer

/** Starts the broker of `docker-compose.yaml` for tests and points the application to it. */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

  @Bean @ServiceConnection fun rabbitmq() = RabbitMQContainer("rabbitmq:4.3.2-management-alpine")
}
