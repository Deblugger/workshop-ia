package com.workshop.demo.integration

import com.fasterxml.jackson.databind.ObjectMapper
import com.workshop.demo.dto.JobRequest
import com.workshop.demo.dto.JobUpdateRequest
import com.workshop.demo.entity.*
import com.workshop.demo.repository.OutletRepository
import com.workshop.demo.repository.UserRepository
import com.workshop.demo.repository.VehicleRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.util.UUID

class JobIntegrationTest : AbstractIntegrationTest() {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var outletRepository: OutletRepository
    @Autowired lateinit var vehicleRepository: VehicleRepository
    @Autowired lateinit var userRepository: UserRepository

    private lateinit var testOutlet: OutletEntity
    private lateinit var testUser: AppUserEntity
    private val vehicleFin = "JOBTEST1234567890"
    private val externalOutletId = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        testOutlet = outletRepository.save(OutletEntity(outletId = externalOutletId, name = "Test Outlet", country = "DE"))
        vehicleRepository.save(VehicleEntity(fin = vehicleFin, licensePlate = "JOB-TEST-001", brand = "BMW"))

        // Create a real user matching @WithMockUser so UserContextFilter can resolve it
        testUser = userRepository.findByUsername("user").orElseGet {
            userRepository.save(
                AppUserEntity(name = "Test User", username = "user", password = "encoded", role = UserRole.ADMIN, outlet = testOutlet)
            )
        }
    }

    @Test
    @WithMockUser(username = "user", roles = ["ADMIN"])
    fun `POST job creates and returns 201`() {
        mockMvc.post("/api/jobs") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                JobRequest(outletId = externalOutletId, vehicleFin = vehicleFin)
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("PENDING") }
            jsonPath("$.outletId") { value(externalOutletId.toString()) }
            jsonPath("$.vehicleFin") { value(vehicleFin) }
        }
    }

    @Test
    @WithMockUser(username = "user", roles = ["ADMIN"])
    fun `PATCH job updates status`() {
        val createResponse = mockMvc.post("/api/jobs") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                JobRequest(outletId = externalOutletId, vehicleFin = vehicleFin)
            )
        }.andReturn().response.contentAsString

        val jobId = objectMapper.readTree(createResponse)["jobId"].asText()

        mockMvc.patch("/api/jobs/$jobId") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(JobUpdateRequest(status = JobStatus.IN_PROGRESS))
        }.andExpect {
            status { isOk() }
            jsonPath("$.status") { value("IN_PROGRESS") }
        }
    }

    @Test
    @WithMockUser(username = "user", roles = ["ADMIN"])
    fun `GET jobs by outlet returns correct results`() {
        mockMvc.post("/api/jobs") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                JobRequest(outletId = externalOutletId, vehicleFin = vehicleFin)
            )
        }

        mockMvc.get("/api/jobs/outlet/$externalOutletId").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
        }
    }

    // ─── Disabled outlet tests ──────────────────────────────────────

    @Test
    @WithMockUser(username = "user", roles = ["ADMIN"])
    fun `POST job returns 400 when outlet is disabled`() {
        testOutlet.disabled = true
        outletRepository.save(testOutlet)

        mockMvc.post("/api/jobs") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                JobRequest(outletId = externalOutletId, vehicleFin = vehicleFin)
            )
        }.andExpect {
            status { isBadRequest() }
        }
    }
}
