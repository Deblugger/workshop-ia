package com.workshop.demo.dto

import com.workshop.demo.entity.OutletEntity
import java.util.UUID

data class OutletResponse(
    val outletId: UUID,
    val name: String,
    val country: String?,
    val disabled: Boolean
)

fun OutletEntity.toResponse() = OutletResponse(
    outletId = outletId,
    name = name,
    country = country,
    disabled = disabled
)
