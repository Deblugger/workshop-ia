package com.workshop.demo.controller

import com.workshop.demo.dto.VehicleRequest
import com.workshop.demo.dto.VehicleResponse
import com.workshop.demo.service.VehicleService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/vehicles")
class VehicleController(private val vehicleService: VehicleService) {

    @GetMapping
    fun getAll(): ResponseEntity<List<VehicleResponse>> = ResponseEntity.ok(vehicleService.getAll())

    @GetMapping("/{fin}")
    fun getByFin(@PathVariable fin: String): ResponseEntity<VehicleResponse> =
        ResponseEntity.ok(vehicleService.getByFin(fin))

    @PostMapping
    fun create(@Valid @RequestBody request: VehicleRequest): ResponseEntity<VehicleResponse> =
        ResponseEntity.status(HttpStatus.CREATED).body(vehicleService.create(request))

    @PutMapping("/{fin}")
    fun update(
        @PathVariable fin: String,
        @Valid @RequestBody request: VehicleRequest
    ): ResponseEntity<VehicleResponse> = ResponseEntity.ok(vehicleService.update(fin, request))

    @DeleteMapping("/{fin}")
    fun delete(@PathVariable fin: String): ResponseEntity<Void> {
        vehicleService.delete(fin)
        return ResponseEntity.noContent().build()
    }
}
