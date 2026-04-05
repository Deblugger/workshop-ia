package com.workshop.demo.repository

import com.workshop.demo.entity.AppUserEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional
import java.util.UUID

interface UserRepository : JpaRepository<AppUserEntity, UUID> {
    fun findByUsername(username: String): Optional<AppUserEntity>
    fun existsByUsername(username: String): Boolean
    fun findAllByOutletOutletId(outletId: UUID): List<AppUserEntity>
}
