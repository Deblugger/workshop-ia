package com.workshop.demo.repository

import com.workshop.demo.entity.JobActivityEntity
import com.workshop.demo.entity.JobStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional
import java.util.UUID

interface JobActivityRepository : JpaRepository<JobActivityEntity, UUID> {
    fun findAllByJobJobIdOrderByChangedAtDesc(jobId: UUID): List<JobActivityEntity>
    fun findFirstByJobJobIdAndToStatusOrderByChangedAtDesc(jobId: UUID, toStatus: JobStatus): Optional<JobActivityEntity>
}
