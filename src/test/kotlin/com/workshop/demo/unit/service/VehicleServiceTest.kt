package com.workshop.demo.unit.service

import com.workshop.demo.dto.VehicleRequest
import com.workshop.demo.entity.VehicleEntity
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.VehicleRepository
import com.workshop.demo.service.VehicleService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.Optional

class VehicleServiceTest {

    private val vehicleRepository: VehicleRepository = mockk()
    private val vehicleService = VehicleService(vehicleRepository)

    private val fin = "WVWZZZ1JZ3W386752"
    private val testVehicle = VehicleEntity(
        fin = fin,
        licensePlate = "ABC-1234",
        color = "Red",
        brand = "Volkswagen",
        model = "Golf",
        year = 2020,
        mileage = 50000
    )

    @Test
    fun `getAll returns mapped responses`() {
        every { vehicleRepository.findAll() } returns listOf(testVehicle)

        val result = vehicleService.getAll()

        assertThat(result).hasSize(1)
        assertThat(result[0].fin).isEqualTo(fin)
        assertThat(result[0].brand).isEqualTo("Volkswagen")
    }

    @Test
    fun `getByFin returns vehicle when found`() {
        every { vehicleRepository.findById(fin) } returns Optional.of(testVehicle)

        val result = vehicleService.getByFin(fin)

        assertThat(result.fin).isEqualTo(fin)
        assertThat(result.model).isEqualTo("Golf")
    }

    @Test
    fun `getByFin throws NotFoundException when vehicle does not exist`() {
        every { vehicleRepository.findById(fin) } returns Optional.empty()

        assertThatThrownBy { vehicleService.getByFin(fin) }
            .isInstanceOf(NotFoundException::class.java)
            .hasMessageContaining(fin)
    }

    @Test
    fun `create saves and returns vehicle`() {
        val request = VehicleRequest(fin = fin, licensePlate = "XYZ-9999", brand = "Honda")
        every { vehicleRepository.existsById(fin) } returns false
        every { vehicleRepository.existsByLicensePlate("XYZ-9999") } returns false
        every { vehicleRepository.save(any()) } returns testVehicle

        val result = vehicleService.create(request)

        assertThat(result.fin).isEqualTo(fin)
        verify { vehicleRepository.save(any()) }
    }

    @Test
    fun `create throws when FIN already exists`() {
        val request = VehicleRequest(fin = fin, licensePlate = "NEW-001")
        every { vehicleRepository.existsById(fin) } returns true

        assertThatThrownBy { vehicleService.create(request) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining(fin)
    }

    @Test
    fun `create throws when license plate already registered`() {
        val request = VehicleRequest(fin = fin, licensePlate = "DUPE-001")
        every { vehicleRepository.existsById(fin) } returns false
        every { vehicleRepository.existsByLicensePlate("DUPE-001") } returns true

        assertThatThrownBy { vehicleService.create(request) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("DUPE-001")
    }

    @Test
    fun `delete removes vehicle`() {
        every { vehicleRepository.existsById(fin) } returns true
        every { vehicleRepository.deleteById(fin) } returns Unit

        vehicleService.delete(fin)

        verify { vehicleRepository.deleteById(fin) }
    }

    @Test
    fun `delete throws NotFoundException when vehicle does not exist`() {
        every { vehicleRepository.existsById(fin) } returns false

        assertThatThrownBy { vehicleService.delete(fin) }
            .isInstanceOf(NotFoundException::class.java)
    }
}
