package com.workshop.demo.dto

import com.workshop.demo.entity.JobEntity
import com.workshop.demo.entity.JobStatus
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.time.LocalDateTime
import java.util.UUID

data class JobRequest(
    @field:NotNull val outletId: UUID,
    val userId: UUID? = null,
    @field:NotBlank val vehicleFin: String,
    val status: JobStatus = JobStatus.PENDING
)

data class JobUpdateRequest(
    val userId: UUID? = null,
    val status: JobStatus? = null
)

data class JobResponse(
    val jobId: UUID,
    val outletId: UUID,
    val userId: UUID?,
    val vehicleFin: String,
    val acceptanceDate: LocalDateTime,
    val lastModification: LocalDateTime,
    val status: JobStatus
)

fun JobEntity.toResponse() = JobResponse(
    jobId = jobId!!,
    outletId = outlet.outletId,
    userId = user?.userId,
    vehicleFin = vehicle.fin,
    acceptanceDate = acceptanceDate,
    lastModification = lastModification,
    status = status
)
