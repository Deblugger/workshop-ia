package com.workshop.demo.system

import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.Test

class VehicleSystemTest : AbstractSystemTest() {

    private val fin = "SYSV1234567890001"

    @Test
    fun `full CRUD lifecycle for a vehicle`() {
        val token = obtainAdminToken()

        // Create
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""
                {
                    "fin": "$fin",
                    "licensePlate": "SYS-001-AB",
                    "color": "White",
                    "brand": "Ford",
                    "model": "Focus",
                    "year": 2022,
                    "mileage": 10000
                }
            """.trimIndent())
        .`when`().post("/vehicles")
        .then()
            .statusCode(201)
            .body("fin", equalTo(fin))
            .body("brand", equalTo("Ford"))
            .body("color", equalTo("White"))

        // Read
        given()
            .header("Authorization", "Bearer $token")
        .`when`().get("/vehicles/$fin")
        .then()
            .statusCode(200)
            .body("licensePlate", equalTo("SYS-001-AB"))

        // Update
        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""
                {
                    "fin": "$fin",
                    "licensePlate": "SYS-001-AB",
                    "color": "Black",
                    "brand": "Ford",
                    "model": "Focus",
                    "year": 2022,
                    "mileage": 15000
                }
            """.trimIndent())
        .`when`().put("/vehicles/$fin")
        .then()
            .statusCode(200)
            .body("color", equalTo("Black"))
            .body("mileage", equalTo(15000))

        // List all
        given()
            .header("Authorization", "Bearer $token")
        .`when`().get("/vehicles")
        .then()
            .statusCode(200)
            .body("size()", notNullValue())

        // Delete
        given()
            .header("Authorization", "Bearer $token")
        .`when`().delete("/vehicles/$fin")
        .then()
            .statusCode(204)

        // Verify deleted
        given()
            .header("Authorization", "Bearer $token")
        .`when`().get("/vehicles/$fin")
        .then()
            .statusCode(404)
    }

    @Test
    fun `request without token returns 401`() {
        given()
        .`when`().get("/vehicles")
        .then()
            .statusCode(401)
    }

    @Test
    fun `duplicate FIN returns 400`() {
        val token = obtainAdminToken()
        val dupFin = "DUPEV123456789001"

        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"fin":"$dupFin","licensePlate":"DUP-100"}""")
        .`when`().post("/vehicles")
        .then().statusCode(201)

        given()
            .header("Authorization", "Bearer $token")
            .contentType(ContentType.JSON)
            .body("""{"fin":"$dupFin","licensePlate":"DUP-200"}""")
        .`when`().post("/vehicles")
        .then().statusCode(400)
    }
}
