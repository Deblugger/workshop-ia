package com.workshop.demo.service

import com.workshop.demo.dto.UserRequest
import com.workshop.demo.dto.UserResponse
import com.workshop.demo.dto.UserUpdateRequest
import com.workshop.demo.dto.toResponse
import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.OutletRepository
import com.workshop.demo.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class UserService(
    private val userRepository: UserRepository,
    private val outletRepository: OutletRepository,
    private val passwordEncoder: PasswordEncoder
) {
    fun getAll(): List<UserResponse> = userRepository.findAll().map { it.toResponse() }

    fun getById(id: UUID): UserResponse = findById(id).toResponse()

    fun create(request: UserRequest): UserResponse {
        if (userRepository.existsByUsername(request.username)) {
            throw IllegalArgumentException("Username '${request.username}' already exists")
        }
        val outlet = request.outletId?.let {
            outletRepository.findByOutletId(it).orElseThrow { NotFoundException("Outlet $it not found") }
        }
        return userRepository.save(
            AppUserEntity(
                name = request.name,
                username = request.username,
                password = passwordEncoder.encode(request.password),
                role = request.role,
                outlet = outlet
            )
        ).toResponse()
    }

    fun update(id: UUID, request: UserUpdateRequest): UserResponse {
        val user = findById(id)
        request.name?.let { user.name = it }
        request.role?.let { user.role = it }
        request.outletId?.let { outletId ->
            user.outlet = outletRepository.findByOutletId(outletId)
                .orElseThrow { NotFoundException("Outlet $outletId not found") }
        }
        return userRepository.save(user).toResponse()
    }

    fun delete(id: UUID) {
        if (!userRepository.existsById(id)) throw NotFoundException("User $id not found")
        userRepository.deleteById(id)
    }

    fun findEntityById(id: UUID): AppUserEntity = findById(id)

    private fun findById(id: UUID): AppUserEntity =
        userRepository.findById(id).orElseThrow { NotFoundException("User $id not found") }
}
