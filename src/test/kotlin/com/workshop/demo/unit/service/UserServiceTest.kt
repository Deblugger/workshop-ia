package com.workshop.demo.unit.service

import com.workshop.demo.dto.UserRequest
import com.workshop.demo.dto.UserUpdateRequest
import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.entity.UserRole
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.OutletRepository
import com.workshop.demo.repository.UserRepository
import com.workshop.demo.service.UserService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.util.Optional
import java.util.UUID

class UserServiceTest {

    private val userRepository: UserRepository = mockk()
    private val outletRepository: OutletRepository = mockk()
    private val passwordEncoder = BCryptPasswordEncoder()
    private val userService = UserService(userRepository, outletRepository, passwordEncoder)

    private val userId: UUID = UUID.randomUUID()
    private val testUser = AppUserEntity(
        userId = userId,
        name = "John Doe",
        username = "johndoe",
        password = passwordEncoder.encode("password"),
        role = UserRole.TECHNICIAN
    )

    @Test
    fun `create encodes password and saves user`() {
        val request = UserRequest(name = "Jane", username = "jane", password = "secret", role = UserRole.RECEPTIONIST)
        every { userRepository.existsByUsername("jane") } returns false
        every { userRepository.save(any()) } answers {
            firstArg<AppUserEntity>().also { it.let { u -> AppUserEntity(userId = UUID.randomUUID(), name = u.name, username = u.username, password = u.password, role = u.role) } }
        }
        // Use a simpler mock return
        val savedUser = AppUserEntity(userId = UUID.randomUUID(), name = "Jane", username = "jane",
            password = passwordEncoder.encode("secret"), role = UserRole.RECEPTIONIST)
        every { userRepository.save(any()) } returns savedUser

        val result = userService.create(request)

        assertThat(result.username).isEqualTo("jane")
        assertThat(result.role).isEqualTo(UserRole.RECEPTIONIST)
        verify { userRepository.save(match { passwordEncoder.matches("secret", it.password) }) }
    }

    @Test
    fun `create throws when username already exists`() {
        val request = UserRequest(name = "John", username = "johndoe", password = "pass", role = UserRole.TECHNICIAN)
        every { userRepository.existsByUsername("johndoe") } returns true

        assertThatThrownBy { userService.create(request) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("johndoe")
    }

    @Test
    fun `getById returns user when found`() {
        every { userRepository.findById(userId) } returns Optional.of(testUser)

        val result = userService.getById(userId)

        assertThat(result.userId).isEqualTo(userId)
        assertThat(result.name).isEqualTo("John Doe")
    }

    @Test
    fun `getById throws NotFoundException when not found`() {
        val randomId = UUID.randomUUID()
        every { userRepository.findById(randomId) } returns Optional.empty()

        assertThatThrownBy { userService.getById(randomId) }
            .isInstanceOf(NotFoundException::class.java)
    }

    @Test
    fun `update applies partial changes`() {
        every { userRepository.findById(userId) } returns Optional.of(testUser)
        every { userRepository.save(any()) } answers { firstArg() }

        val result = userService.update(userId, UserUpdateRequest(name = "John Updated", role = UserRole.ADMIN))

        assertThat(result.name).isEqualTo("John Updated")
        assertThat(result.role).isEqualTo(UserRole.ADMIN)
    }

    @Test
    fun `delete removes user`() {
        every { userRepository.existsById(userId) } returns true
        every { userRepository.deleteById(userId) } returns Unit

        userService.delete(userId)

        verify { userRepository.deleteById(userId) }
    }
}
