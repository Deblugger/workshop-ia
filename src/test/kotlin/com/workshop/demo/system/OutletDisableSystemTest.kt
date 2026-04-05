package com.workshop.demo.system

import com.workshop.demo.service.OutletEventListener
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import java.util.UUID

class OutletDisableSystemTest : AbstractSystemTest() {

    @Autowired
    lateinit var rabbitTemplate: RabbitTemplate

    private val vehicleFin = "OUTDIS12345678901" // exactly 17 chars

    @BeforeAll
    fun createVehicle() {
        val token = obtainAdminToken()
        // Silently ignored if vehicle was already created by a previous run
        runCatching {
            given()
                .header("Authorization", "Bearer $token")
                .contentType(ContentType.JSON)
                .body("""{"fin":"$vehicleFin","licensePlate":"OUT-DIS-001","brand":"Seat"}""")
            .`when`().post("/vehicles")
        }
    }

    @BeforeEach
    fun resetWireMock() {
        wireMockServer.resetRequests()
    }

    @Test
    fun `disabling outlet via RabbitMQ closes all its jobs`() {
        val token = obtainAdminToken()
        val outletId = UUID.randomUUID()

        // Create a job — this also auto-creates the outlet in the DB
        val jobId = given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201).extract().jsonPath().getString("jobId")

        // Move to IN_PROGRESS to confirm non-PENDING jobs are also closed
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"status":"IN_PROGRESS"}""")
        .`when`().patch("/jobs/$jobId")
        .then().statusCode(200)

        // Publish outlet.disable event via RabbitTemplate
        rabbitTemplate.convertAndSend("workshop.outlets", "outlet.disable",
            OutletEventListener.OutletDisableEvent(outletId))

        // Wait until the job is CLOSED (listener is async)
        waitUntil {
            given().header("Authorization", "Bearer $token")
                .`when`().get("/jobs/$jobId")
                .then().extract().jsonPath().getString("status") == "CLOSED"
        }

        // Verify the outlet itself is marked disabled
        given()
            .header("Authorization", "Bearer $token")
        .`when`().get("/outlets/$outletId")
        .then()
            .statusCode(200)
            .body("disabled", equalTo(true))
    }

    @Test
    fun `creating a job for a disabled outlet returns 400`() {
        val token = obtainAdminToken()
        val outletId = UUID.randomUUID()

        // Create a job to materialise the outlet in our DB
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201)

        // Disable the outlet via RabbitMQ
        rabbitTemplate.convertAndSend("workshop.outlets", "outlet.disable",
            OutletEventListener.OutletDisableEvent(outletId))

        // Wait until outlet is disabled
        waitUntil {
            given().header("Authorization", "Bearer $token")
                .`when`().get("/outlets/$outletId")
                .then().extract().jsonPath().getBoolean("disabled")
        }

        // Attempt to create another job for the same outlet — must be rejected
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(400)
    }

    @Test
    fun `disabling outlets by country closes all their jobs`() {
        val token = obtainAdminToken()
        val outletId1 = UUID.randomUUID()
        val outletId2 = UUID.randomUUID()

        // Create one job per outlet to materialise both (WireMock returns country=DE for all)
        val jobId1 = given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId1","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201).extract().jsonPath().getString("jobId")

        val jobId2 = given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId2","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201).extract().jsonPath().getString("jobId")

        // Disable all DE outlets via RabbitMQ
        rabbitTemplate.convertAndSend("workshop.outlets", "outlet.disable.country",
            OutletEventListener.OutletDisableByCountryEvent("DE"))

        // Both jobs should end up CLOSED
        waitUntil {
            val s1 = given().header("Authorization", "Bearer $token")
                .`when`().get("/jobs/$jobId1").then().extract().jsonPath().getString("status")
            val s2 = given().header("Authorization", "Bearer $token")
                .`when`().get("/jobs/$jobId2").then().extract().jsonPath().getString("status")
            s1 == "CLOSED" && s2 == "CLOSED"
        }
    }
}
