package com.workshop.demo.dto

import com.workshop.demo.entity.VehicleEntity
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class VehicleRequest(
    @field:NotBlank
    @field:Size(min = 17, max = 17, message = "FIN/VIN must be exactly 17 characters")
    val fin: String,

    @field:NotBlank
    val licensePlate: String,

    val color: String? = null,
    val brand: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val mileage: Int? = null
)

data class VehicleResponse(
    val fin: String,
    val licensePlate: String,
    val color: String?,
    val brand: String?,
    val model: String?,
    val year: Int?,
    val mileage: Int?
)

fun VehicleEntity.toResponse() = VehicleResponse(
    fin = fin,
    licensePlate = licensePlate,
    color = color,
    brand = brand,
    model = model,
    year = year,
    mileage = mileage
)
