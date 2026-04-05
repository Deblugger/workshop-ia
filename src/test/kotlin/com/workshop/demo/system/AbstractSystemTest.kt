package com.workshop.demo.system

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.RabbitMQContainer
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractSystemTest {

    @LocalServerPort
    var port: Int = 0

    @BeforeAll
    fun setUpSystem() {
        RestAssured.port = port
        RestAssured.basePath = "/api"
        // Attempt admin registration — silently ignored if user already exists from a previous test class
        runCatching {
            RestAssured.given()
                .contentType(ContentType.JSON)
                .body("""{"name":"Admin","username":"admin","password":"admin123","role":"ADMIN"}""")
                .post("/auth/register")
        }
    }

    @BeforeEach
    fun resetRestAssured() {
        RestAssured.port = port
        RestAssured.basePath = "/api"
    }

    protected fun waitUntil(timeoutMs: Long = 10_000, pollMs: Long = 200, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (runCatching { condition() }.getOrDefault(false)) return
            Thread.sleep(pollMs)
        }
        error("Condition not met within ${timeoutMs}ms")
    }

    protected fun obtainAdminToken(): String = RestAssured.given()
        .contentType(ContentType.JSON)
        .body("""{"username":"admin","password":"admin123"}""")
        .post("/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .path("token")

    companion object {
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("workshop_system_test")
            .withUsername("sys_user")
            .withPassword("sys_pass")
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
