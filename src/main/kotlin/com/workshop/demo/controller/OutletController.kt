package com.workshop.demo.controller

import com.workshop.demo.dto.OutletResponse
import com.workshop.demo.service.OutletService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/outlets")
class OutletController(private val outletService: OutletService) {

    @GetMapping
    fun getAll(): ResponseEntity<List<OutletResponse>> = ResponseEntity.ok(outletService.getAll())

    @GetMapping("/{outletId}")
    fun getByOutletId(@PathVariable outletId: UUID): ResponseEntity<OutletResponse> =
        ResponseEntity.ok(outletService.getByOutletId(outletId))
}
