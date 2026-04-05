package com.workshop.demo.repository

import com.workshop.demo.entity.JobEntity
import com.workshop.demo.entity.JobStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface JobRepository : JpaRepository<JobEntity, UUID> {
    fun findAllByOutletOutletId(outletId: UUID): List<JobEntity>
    fun findAllByUserUserId(userId: UUID): List<JobEntity>
    fun findAllByVehicleFin(fin: String): List<JobEntity>
    fun findAllByStatus(status: JobStatus): List<JobEntity>
}
