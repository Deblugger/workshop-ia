package com.workshop.demo.service

import com.workshop.demo.config.RabbitMQConfig
import com.workshop.demo.repository.OutletRepository
import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OutletEventListener(
    private val outletRepository: OutletRepository,
    private val jobService: JobService
) {

    private val log = LoggerFactory.getLogger(javaClass)

    data class OutletDisableEvent(val outletId: UUID)
    data class OutletDisableByCountryEvent(val country: String)

    @RabbitListener(queues = [RabbitMQConfig.QUEUE_OUTLET_DISABLE])
    fun handleDisableOutlet(event: OutletDisableEvent) {
        val outlet = outletRepository.findByOutletId(event.outletId).orElse(null)
        if (outlet == null) {
            log.warn("Received disable event for unknown outlet {}", event.outletId)
            return
        }
        outlet.disabled = true
        outletRepository.save(outlet)
        log.info("Outlet {} ('{}') disabled via RabbitMQ event", event.outletId, outlet.name)
        jobService.closeJobsForOutlet(event.outletId)
    }

    @RabbitListener(queues = [RabbitMQConfig.QUEUE_OUTLET_DISABLE_BY_COUNTRY])
    fun handleDisableOutletsByCountry(event: OutletDisableByCountryEvent) {
        val outlets = outletRepository.findAllByCountry(event.country)
        if (outlets.isEmpty()) {
            log.warn("Received disable-by-country event for '{}' but no outlets found", event.country)
            return
        }
        outlets.forEach { it.disabled = true }
        outletRepository.saveAll(outlets)
        log.info("Disabled {} outlet(s) in country '{}' via RabbitMQ event", outlets.size, event.country)
        outlets.forEach { jobService.closeJobsForOutlet(it.outletId) }
    }
}
