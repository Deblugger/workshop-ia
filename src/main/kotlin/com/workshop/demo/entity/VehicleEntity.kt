package com.workshop.demo.entity

import jakarta.persistence.*

@Entity
@Table(name = "vehicle")
class VehicleEntity(
    @Id
    @Column(name = "fin", length = 17)
    val fin: String,

    @Column(name = "license_plate", unique = true, nullable = false)
    var licensePlate: String,

    @Column(name = "color")
    var color: String? = null,

    @Column(name = "brand")
    var brand: String? = null,

    @Column(name = "model")
    var model: String? = null,

    @Column(name = "year")
    var year: Int? = null,

    @Column(name = "mileage")
    var mileage: Int? = null
)
