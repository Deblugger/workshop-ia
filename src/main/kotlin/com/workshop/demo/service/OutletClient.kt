package com.workshop.demo.service

import com.workshop.demo.config.OutletServiceProperties
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.util.UUID

@Component
class OutletClient(private val outletServiceProperties: OutletServiceProperties) {

    private val log = LoggerFactory.getLogger(javaClass)
    private val restClient = RestClient.create()

    data class ExternalOutletResponse(
        val outletId: UUID,
        val name: String,
        val country: String?,
        val userBelongsToOutlet: Boolean
    )

    fun fetchOutlet(outletId: UUID, userId: UUID?): ExternalOutletResponse {
        try {
            val response = restClient.get()
                .uri("${outletServiceProperties.url}/outlets/{outletId}") { uriBuilder ->
                    uriBuilder.apply { userId?.let { queryParam("userId", it.toString()) } }
                        .build(outletId)
                }
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(ExternalOutletResponse::class.java)

            log.info("Fetched outlet '{}': name={}, country={}", outletId, response?.name, response?.country)
            return response ?: throw IllegalStateException("Empty response from outlet service")
        } catch (ex: Exception) {
            log.error("Failed to fetch outlet '{}': {}", outletId, ex.message)
            throw ex
        }
    }
}
