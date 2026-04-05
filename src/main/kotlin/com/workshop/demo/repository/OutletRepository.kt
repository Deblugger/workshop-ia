package com.workshop.demo.repository

import com.workshop.demo.entity.OutletEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional
import java.util.UUID

interface OutletRepository : JpaRepository<OutletEntity, UUID> {
    fun findByOutletId(outletId: UUID): Optional<OutletEntity>
    fun findAllByCountry(country: String): List<OutletEntity>
}
