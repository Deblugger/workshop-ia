package com.workshop.demo.service

import com.workshop.demo.config.RabbitMQConfig
import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.stereotype.Component
import java.time.LocalDateTime
import java.util.UUID

@Component
class JobEventPublisher(private val rabbitTemplate: RabbitTemplate) {

    private val log = LoggerFactory.getLogger(javaClass)

    data class JobBlockedEvent(
        val jobId: UUID,
        val reason: String,
        val blockedBy: String,
        val blockedAt: LocalDateTime
    )

    data class JobUnblockedEvent(
        val jobId: UUID,
        val unblockedBy: String,
        val unblockedAt: LocalDateTime
    )

    fun publishBlocked(jobId: UUID, reason: String, blockedByUsername: String, blockedAt: LocalDateTime) {
        val event = JobBlockedEvent(jobId, reason, blockedByUsername, blockedAt)
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY_BLOCKED, event)
            log.info("Published BLOCKED event for job {}", jobId)
        } catch (ex: Exception) {
            log.warn("Failed to publish BLOCKED event for job {}: {}", jobId, ex.message)
        }
    }

    fun publishUnblocked(jobId: UUID, unblockedByUsername: String, unblockedAt: LocalDateTime) {
        val event = JobUnblockedEvent(jobId, unblockedByUsername, unblockedAt)
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY_UNBLOCKED, event)
            log.info("Published UNBLOCKED event for job {}", jobId)
        } catch (ex: Exception) {
            log.warn("Failed to publish UNBLOCKED event for job {}: {}", jobId, ex.message)
        }
    }
}
