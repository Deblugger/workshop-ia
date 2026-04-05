package com.workshop.demo.unit.service

import com.workshop.demo.entity.OutletEntity
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.OutletRepository
import com.workshop.demo.service.OutletClient
import com.workshop.demo.service.OutletClient.ExternalOutletResponse
import com.workshop.demo.service.OutletService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.UUID

class OutletServiceTest {

    private val outletRepository: OutletRepository = mockk()
    private val outletClient: OutletClient = mockk()
    private val outletService = OutletService(outletRepository, outletClient)

    private val outletId: UUID = UUID.randomUUID()
    private val testOutlet = OutletEntity(outletId = outletId, name = "Main Workshop", country = "DE")

    @Test
    fun `getAll returns mapped responses`() {
        every { outletRepository.findAll() } returns listOf(testOutlet)

        val result = outletService.getAll()

        assertThat(result).hasSize(1)
        assertThat(result[0].name).isEqualTo("Main Workshop")
        assertThat(result[0].country).isEqualTo("DE")
    }

    @Test
    fun `getByOutletId returns outlet when found`() {
        every { outletRepository.findByOutletId(outletId) } returns Optional.of(testOutlet)

        val result = outletService.getByOutletId(outletId)

        assertThat(result.outletId).isEqualTo(outletId)
        assertThat(result.name).isEqualTo("Main Workshop")
    }

    @Test
    fun `getByOutletId throws NotFoundException when not found`() {
        val randomId = UUID.randomUUID()
        every { outletRepository.findByOutletId(randomId) } returns Optional.empty()

        assertThatThrownBy { outletService.getByOutletId(randomId) }
            .isInstanceOf(NotFoundException::class.java)
    }

    @Test
    fun `findOrCreateFromExternal creates outlet when not in DB`() {
        val userId = UUID.randomUUID()
        every { outletClient.fetchOutlet(outletId, userId) } returns
                ExternalOutletResponse(outletId = outletId, name = "Berlin HQ", country = "DE", userBelongsToOutlet = true)
        every { outletRepository.findByOutletId(outletId) } returns Optional.empty()
        every { outletRepository.save(any()) } answers { firstArg() }

        val result = outletService.findOrCreateFromExternal(outletId, userId)

        assertThat(result.name).isEqualTo("Berlin HQ")
        assertThat(result.country).isEqualTo("DE")
        verify { outletRepository.save(match { it.name == "Berlin HQ" && it.country == "DE" }) }
    }

    @Test
    fun `findOrCreateFromExternal returns existing outlet when already in DB`() {
        val userId = UUID.randomUUID()
        every { outletClient.fetchOutlet(outletId, userId) } returns
                ExternalOutletResponse(outletId = outletId, name = "Main Workshop", country = "DE", userBelongsToOutlet = true)
        every { outletRepository.findByOutletId(outletId) } returns Optional.of(testOutlet)

        val result = outletService.findOrCreateFromExternal(outletId, userId)

        assertThat(result.outletId).isEqualTo(outletId)
        verify(exactly = 0) { outletRepository.save(any()) }
    }

    @Test
    fun `findOrCreateFromExternal throws when user does not belong to outlet`() {
        val userId = UUID.randomUUID()
        every { outletClient.fetchOutlet(outletId, userId) } returns
                ExternalOutletResponse(outletId = outletId, name = "Other", country = "FR", userBelongsToOutlet = false)

        assertThatThrownBy { outletService.findOrCreateFromExternal(outletId, userId) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("does not belong")
    }
}
