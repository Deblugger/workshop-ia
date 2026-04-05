package com.workshop.demo.service

import com.workshop.demo.config.NotificationProperties
import com.workshop.demo.entity.JobStatus
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.util.UUID

@Component
class NotificationClient(private val notificationProperties: NotificationProperties) {

    private val log = LoggerFactory.getLogger(javaClass)
    private val restClient = RestClient.create()

    data class NotificationPayload(val jobId: UUID, val status: String)

    fun notifyJobStatusChange(jobId: UUID, status: JobStatus) {
        try {
            restClient.post()
                .uri(notificationProperties.url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(NotificationPayload(jobId, status.name))
                .retrieve()
                .toBodilessEntity()
            log.info("Notification sent for job {} -> {}", jobId, status)
        } catch (ex: Exception) {
            log.warn("Failed to send notification for job {}: {}", jobId, ex.message)
        }
    }
}
