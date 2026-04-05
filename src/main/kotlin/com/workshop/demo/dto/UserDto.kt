package com.workshop.demo.dto

import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.entity.UserRole
import jakarta.validation.constraints.NotBlank
import java.util.UUID

data class UserRequest(
    @field:NotBlank val name: String,
    @field:NotBlank val username: String,
    @field:NotBlank val password: String,
    val role: UserRole = UserRole.TECHNICIAN,
    val outletId: UUID? = null
)

data class UserUpdateRequest(
    val name: String? = null,
    val role: UserRole? = null,
    val outletId: UUID? = null
)

data class UserResponse(
    val userId: UUID,
    val name: String,
    val username: String,
    val role: UserRole,
    val outletId: UUID?
)

fun AppUserEntity.toResponse() = UserResponse(
    userId = userId!!,
    name = name,
    username = username,
    role = role,
    outletId = outlet?.outletId
)
