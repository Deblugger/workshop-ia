package com.workshop.demo.service

import com.workshop.demo.dto.VehicleRequest
import com.workshop.demo.dto.VehicleResponse
import com.workshop.demo.dto.toResponse
import com.workshop.demo.entity.VehicleEntity
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.VehicleRepository
import org.springframework.stereotype.Service

@Service
class VehicleService(private val vehicleRepository: VehicleRepository) {

    fun getAll(): List<VehicleResponse> = vehicleRepository.findAll().map { it.toResponse() }

    fun getByFin(fin: String): VehicleResponse = findByFin(fin).toResponse()

    fun create(request: VehicleRequest): VehicleResponse {
        if (vehicleRepository.existsById(request.fin)) {
            throw IllegalArgumentException("Vehicle with FIN ${request.fin} already exists")
        }
        if (vehicleRepository.existsByLicensePlate(request.licensePlate)) {
            throw IllegalArgumentException("License plate '${request.licensePlate}' already registered")
        }
        return vehicleRepository.save(
            VehicleEntity(
                fin = request.fin,
                licensePlate = request.licensePlate,
                color = request.color,
                brand = request.brand,
                model = request.model,
                year = request.year,
                mileage = request.mileage
            )
        ).toResponse()
    }

    fun update(fin: String, request: VehicleRequest): VehicleResponse {
        val vehicle = findByFin(fin)
        if (request.licensePlate != vehicle.licensePlate &&
            vehicleRepository.existsByLicensePlate(request.licensePlate)
        ) {
            throw IllegalArgumentException("License plate '${request.licensePlate}' already registered")
        }
        vehicle.licensePlate = request.licensePlate
        vehicle.color = request.color
        vehicle.brand = request.brand
        vehicle.model = request.model
        vehicle.year = request.year
        vehicle.mileage = request.mileage
        return vehicleRepository.save(vehicle).toResponse()
    }

    fun delete(fin: String) {
        if (!vehicleRepository.existsById(fin)) throw NotFoundException("Vehicle $fin not found")
        vehicleRepository.deleteById(fin)
    }

    fun findEntityByFin(fin: String): VehicleEntity = findByFin(fin)

    private fun findByFin(fin: String): VehicleEntity =
        vehicleRepository.findById(fin).orElseThrow { NotFoundException("Vehicle $fin not found") }
}
