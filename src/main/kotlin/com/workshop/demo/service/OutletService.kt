package com.workshop.demo.service

import com.workshop.demo.dto.OutletResponse
import com.workshop.demo.dto.toResponse
import com.workshop.demo.entity.OutletEntity
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.OutletRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class OutletService(
    private val outletRepository: OutletRepository,
    private val outletClient: OutletClient
) {

    fun getAll(): List<OutletResponse> = outletRepository.findAll().map { it.toResponse() }

    fun getByOutletId(outletId: UUID): OutletResponse =
        outletRepository.findByOutletId(outletId)
            .orElseThrow { NotFoundException("Outlet $outletId not found") }
            .toResponse()

    /**
     * Fetches outlet info from the external service, then finds it locally by external ID or creates it.
     * Called during job creation — our DB mirrors the external system's outlet data.
     */
    fun findOrCreateFromExternal(outletId: UUID, userId: UUID?): OutletEntity {
        val external = outletClient.fetchOutlet(outletId, userId)

        if (!external.userBelongsToOutlet) {
            throw IllegalArgumentException("User does not belong to outlet '${external.name}'")
        }

        return outletRepository.findByOutletId(outletId).orElseGet {
            outletRepository.save(OutletEntity(outletId = outletId, name = external.name, country = external.country))
        }
    }

    fun findEntityById(id: UUID): OutletEntity =
        outletRepository.findById(id).orElseThrow { NotFoundException("Outlet $id not found") }
}
