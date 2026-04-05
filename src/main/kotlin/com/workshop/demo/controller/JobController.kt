package com.workshop.demo.controller

import com.workshop.demo.dto.BlockJobRequest
import com.workshop.demo.dto.JobRequest
import com.workshop.demo.dto.JobResponse
import com.workshop.demo.dto.JobUpdateRequest
import com.workshop.demo.service.JobService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/jobs")
class JobController(private val jobService: JobService) {

    @GetMapping
    fun getAll(): ResponseEntity<List<JobResponse>> = ResponseEntity.ok(jobService.getAll())

    @GetMapping("/{id}")
    fun getById(@PathVariable id: UUID): ResponseEntity<JobResponse> =
        ResponseEntity.ok(jobService.getById(id))

    @GetMapping("/outlet/{outletId}")
    fun getByOutlet(@PathVariable outletId: UUID): ResponseEntity<List<JobResponse>> =
        ResponseEntity.ok(jobService.getByOutlet(outletId))

    @GetMapping("/vehicle/{fin}")
    fun getByVehicle(@PathVariable fin: String): ResponseEntity<List<JobResponse>> =
        ResponseEntity.ok(jobService.getByVehicle(fin))

    @PostMapping
    fun create(@Valid @RequestBody request: JobRequest): ResponseEntity<JobResponse> =
        ResponseEntity.status(HttpStatus.CREATED).body(jobService.create(request))

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: UUID,
        @RequestBody request: JobUpdateRequest
    ): ResponseEntity<JobResponse> = ResponseEntity.ok(jobService.update(id, request))

    @PostMapping("/{id}/block")
    fun blockJob(
        @PathVariable id: UUID,
        @Valid @RequestBody request: BlockJobRequest
    ): ResponseEntity<JobResponse> = ResponseEntity.ok(jobService.blockJob(id, request))

    @PostMapping("/{id}/unblock")
    fun unblockJob(@PathVariable id: UUID): ResponseEntity<JobResponse> =
        ResponseEntity.ok(jobService.unblockJob(id))

    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: UUID): ResponseEntity<Void> {
        jobService.delete(id)
        return ResponseEntity.noContent().build()
    }
}
