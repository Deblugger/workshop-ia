package com.workshop.demo.service

import com.workshop.demo.entity.AppUserEntity
import com.workshop.demo.entity.JobEntity
import com.workshop.demo.entity.JobActivityEntity
import com.workshop.demo.entity.JobStatus
import com.workshop.demo.repository.JobActivityRepository
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class JobActivityService(
    private val jobActivityRepository: JobActivityRepository,
    private val jobEventPublisher: JobEventPublisher
) {

    fun record(job: JobEntity, fromStatus: JobStatus, toStatus: JobStatus, changedBy: AppUserEntity, reason: String? = null): JobActivityEntity {
        val now = LocalDateTime.now()
        val activity = jobActivityRepository.save(
            JobActivityEntity(
                job = job,
                fromStatus = fromStatus,
                toStatus = toStatus,
                changedBy = changedBy,
                changedAt = now,
                reason = reason
            )
        )

        if (toStatus == JobStatus.BLOCKED) {
            jobEventPublisher.publishBlocked(job.jobId!!, reason ?: "", changedBy.username, now)
        }
        if (fromStatus == JobStatus.BLOCKED) {
            jobEventPublisher.publishUnblocked(job.jobId!!, changedBy.username, now)
        }

        return activity
    }

    fun findLastBlockActivity(jobId: UUID): JobActivityEntity =
        jobActivityRepository
            .findFirstByJobJobIdAndToStatusOrderByChangedAtDesc(jobId, JobStatus.BLOCKED)
            .orElseThrow { IllegalStateException("No block activity found for job $jobId") }
}
