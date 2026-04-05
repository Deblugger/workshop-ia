package com.workshop.demo.integration

import com.fasterxml.jackson.databind.ObjectMapper
import com.workshop.demo.dto.VehicleRequest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put

class VehicleIntegrationTest : AbstractIntegrationTest() {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    private val fin = "WVWZZZ1JZ3W386752"

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `POST vehicle creates and returns 201`() {
        val request = VehicleRequest(
            fin = fin,
            licensePlate = "IT-123-AB",
            color = "Blue",
            brand = "Volkswagen",
            model = "Golf",
            year = 2023,
            mileage = 0
        )

        mockMvc.post("/api/vehicles") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.fin") { value(fin) }
            jsonPath("$.brand") { value("Volkswagen") }
            jsonPath("$.licensePlate") { value("IT-123-AB") }
        }
    }

    @Test
    @WithMockUser(roles = ["TECHNICIAN"])
    fun `GET vehicle returns 200 when found`() {
        // First create via repository is not possible here since we're testing HTTP layer
        // Create via API with admin privileges
        mockMvc.post("/api/vehicles") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                VehicleRequest(fin = fin, licensePlate = "GET-TEST-001", brand = "Honda")
            )
            with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN"))
        }

        mockMvc.get("/api/vehicles/$fin")
            .andExpect {
                status { isOk() }
                jsonPath("$.fin") { value(fin) }
            }
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `GET vehicle returns 404 for unknown FIN`() {
        mockMvc.get("/api/vehicles/UNKNOWNFIN000000X").andExpect {
            status { isNotFound() }
        }
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `PUT vehicle updates fields`() {
        mockMvc.post("/api/vehicles") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                VehicleRequest(fin = fin, licensePlate = "UPD-001", color = "White", brand = "BMW")
            )
        }

        mockMvc.put("/api/vehicles/$fin") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                VehicleRequest(fin = fin, licensePlate = "UPD-001", color = "Black", brand = "BMW", mileage = 5000)
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.color") { value("Black") }
            jsonPath("$.mileage") { value(5000) }
        }
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `DELETE vehicle returns 204`() {
        mockMvc.post("/api/vehicles") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                VehicleRequest(fin = fin, licensePlate = "DEL-TEST-01")
            )
        }

        mockMvc.delete("/api/vehicles/$fin").andExpect {
            status { isNoContent() }
        }
    }

    @Test
    fun `unauthenticated request returns 401`() {
        mockMvc.get("/api/vehicles").andExpect {
            status { isUnauthorized() }
        }
    }

    @Test
    @WithMockUser(roles = ["TECHNICIAN"])
    fun `DELETE as TECHNICIAN returns 403`() {
        mockMvc.delete("/api/vehicles/$fin").andExpect {
            status { isForbidden() }
        }
    }
}
