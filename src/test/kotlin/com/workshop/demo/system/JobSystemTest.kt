package com.workshop.demo.system

import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import java.util.UUID

class JobSystemTest : AbstractSystemTest() {

    @Test
    fun `full job lifecycle - create outlet from external, create job, complete it`() {
        val token = obtainAdminToken()
        val outletId = UUID.randomUUID()

        // Create vehicle
        val vehicleFin = "JOBSYS12345678901"
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"fin":"$vehicleFin","licensePlate":"JOB-SYS-001","brand":"Audi"}""")
        .`when`().post("/vehicles")
        .then().statusCode(201)

        // Create job — outlet is fetched from external service (WireMock standalone stubs)
        val jobId = given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201)
            .body("status", equalTo("PENDING"))
            .extract().jsonPath().getString("jobId")

        // Transition to IN_PROGRESS
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"status":"IN_PROGRESS"}""")
        .`when`().patch("/jobs/$jobId")
        .then().statusCode(200).body("status", equalTo("IN_PROGRESS"))

        // Transition to COMPLETED
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"status":"COMPLETED"}""")
        .`when`().patch("/jobs/$jobId")
        .then().statusCode(200).body("status", equalTo("COMPLETED"))

        // Verify notification was sent to WireMock
        wireMockServer.verify(
            1,
            com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(
                com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo("/notify")
            )
        )
    }

    @Test
    fun `block and unblock job restores previous status`() {
        val token = obtainAdminToken()
        val outletId = UUID.randomUUID()

        val vehicleFin = "BLKSYS12345678901"
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"fin":"$vehicleFin","licensePlate":"BLK-SYS-001","brand":"BMW"}""")
        .`when`().post("/vehicles")
        .then().statusCode(201)

        // Create job
        val jobId = given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"outletId":"$outletId","vehicleFin":"$vehicleFin"}""")
        .`when`().post("/jobs")
        .then().statusCode(201).extract().jsonPath().getString("jobId")

        // Move to IN_PROGRESS
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"status":"IN_PROGRESS"}""")
        .`when`().patch("/jobs/$jobId")
        .then().statusCode(200)

        // Block the job
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"reason":"Waiting for parts"}""")
        .`when`().post("/jobs/$jobId/block")
        .then().statusCode(200).body("status", equalTo("BLOCKED"))

        // Unblock — should restore to IN_PROGRESS
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
        .`when`().post("/jobs/$jobId/unblock")
        .then().statusCode(200).body("status", equalTo("IN_PROGRESS"))
    }
}
