package com.workshop.demo.integration

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.annotation.Transactional
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.RabbitMQContainer
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Testcontainers
abstract class AbstractIntegrationTest {

    companion object {
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("workshop_test")
            .withUsername("test_user")
            .withPassword("test_pass")
            .apply { start() }

        val rabbitmq: RabbitMQContainer = RabbitMQContainer("rabbitmq:3.13-management-alpine")
            .apply { start() }

        val wireMockServer: WireMockServer = WireMockServer(
            options()
                .dynamicPort()
                .withRootDirectory("wiremock")
                .globalTemplating(true)
        ).apply { start() }

        @DynamicPropertySource
        @JvmStatic
        fun configureProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
            registry.add("spring.rabbitmq.host", rabbitmq::getHost)
            registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort)
            registry.add("spring.rabbitmq.username") { "guest" }
            registry.add("spring.rabbitmq.password") { "guest" }
            registry.add("app.notification.url") { "http://localhost:${wireMockServer.port()}/notify" }
            registry.add("app.outlet-service.url") { "http://localhost:${wireMockServer.port()}" }
        }
    }
}
