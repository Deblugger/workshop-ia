package com.workshop.demo.repository

import com.workshop.demo.entity.VehicleEntity
import org.springframework.data.jpa.repository.JpaRepository

interface VehicleRepository : JpaRepository<VehicleEntity, String> {
    fun existsByLicensePlate(licensePlate: String): Boolean
}
