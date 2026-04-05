package com.workshop.demo.entity

import jakarta.persistence.*
import java.util.UUID

@Entity
@Table(name = "outlet")
class OutletEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    val id: UUID? = null,

    @Column(name = "outlet_id", unique = true, nullable = false)
    val outletId: UUID,

    @Column(name = "name", nullable = false)
    var name: String,

    @Column(name = "country")
    var country: String? = null,

    @Column(name = "disabled", nullable = false)
    var disabled: Boolean = false
)
