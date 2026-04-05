package com.workshop.demo.service

import com.workshop.demo.dto.BlockJobRequest
import com.workshop.demo.dto.JobRequest
import com.workshop.demo.dto.JobResponse
import com.workshop.demo.dto.JobUpdateRequest
import com.workshop.demo.dto.toResponse
import com.workshop.demo.entity.JobEntity
import com.workshop.demo.entity.JobStatus
import com.workshop.demo.entity.UserRole
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.JobRepository
import com.workshop.demo.security.AuthenticatedUserProvider
import org.slf4j.LoggerFactory
import org.springframework.security.access.AccessDeniedException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID

@Service
class JobService(
    private val jobRepository: JobRepository,
    private val outletService: OutletService,
    private val userService: UserService,
    private val vehicleService: VehicleService,
    private val notificationClient: NotificationClient,
    private val jobActivityService: JobActivityService,
    private val authenticatedUserProvider: AuthenticatedUserProvider
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun getAll(): List<JobResponse> = jobRepository.findAll().map { it.toResponse() }

    @Transactional(readOnly = true)
    fun getById(id: UUID): JobResponse = findById(id).toResponse()

    @Transactional(readOnly = true)
    fun getByOutlet(outletId: UUID): List<JobResponse> =
        jobRepository.findAllByOutletOutletId(outletId).map { it.toResponse() }

    @Transactional(readOnly = true)
    fun getByVehicle(fin: String): List<JobResponse> =
        jobRepository.findAllByVehicleFin(fin).map { it.toResponse() }

    fun create(request: JobRequest): JobResponse {
        val currentUser = authenticatedUserProvider.currentUser()
        val outlet = outletService.findOrCreateFromExternal(request.outletId, currentUser.userId)
        if (outlet.disabled) {
            throw IllegalArgumentException("Outlet ${request.outletId} is disabled and cannot accept new jobs")
        }
        val user = request.userId?.let { userService.findEntityById(it) }
        val vehicle = vehicleService.findEntityByFin(request.vehicleFin)
        return jobRepository.save(
            JobEntity(
                outlet = outlet,
                user = user,
                vehicle = vehicle,
                acceptanceDate = LocalDateTime.now(),
                lastModification = LocalDateTime.now(),
                status = request.status
            )
        ).toResponse()
    }

    @Transactional
    fun closeJobsForOutlet(outletId: UUID) {
        val jobs = jobRepository.findAllByOutletOutletId(outletId)
            .filter { it.status != JobStatus.CLOSED }
        if (jobs.isEmpty()) return
        val now = LocalDateTime.now()
        jobs.forEach {
            it.status = JobStatus.CLOSED
            it.lastModification = now
        }
        jobRepository.saveAll(jobs)
        log.info("Closed {} job(s) for disabled outlet {}", jobs.size, outletId)
    }

    @Transactional
    fun update(id: UUID, request: JobUpdateRequest): JobResponse {
        val job = findById(id)
        val previousStatus = job.status

        request.userId?.let { job.user = userService.findEntityById(it) }
        request.status?.let { job.status = it }
        job.lastModification = LocalDateTime.now()

        val saved = jobRepository.save(job)

        val newStatus = request.status
        if (newStatus != null && newStatus != previousStatus &&
            (newStatus == JobStatus.COMPLETED || newStatus == JobStatus.CANCELLED)
        ) {
            notificationClient.notifyJobStatusChange(saved.jobId!!, saved.status)
        }

        return saved.toResponse()
    }

    @Transactional
    fun blockJob(id: UUID, request: BlockJobRequest): JobResponse {
        val job = findById(id)

        if (job.status == JobStatus.BLOCKED) {
            throw IllegalArgumentException("Job $id is already blocked")
        }

        val currentUser = authenticatedUserProvider.currentUser()

        if (currentUser.role != UserRole.ADMIN && currentUser.outlet?.outletId != job.outlet.outletId) {
            throw AccessDeniedException("You can only block jobs from your own outlet")
        }

        val previousStatus = job.status
        job.status = JobStatus.BLOCKED
        job.lastModification = LocalDateTime.now()
        val saved = jobRepository.save(job)

        jobActivityService.record(saved, previousStatus, JobStatus.BLOCKED, currentUser, request.reason)

        return saved.toResponse()
    }

    @Transactional
    fun unblockJob(id: UUID): JobResponse {
        val job = findById(id)

        if (job.status != JobStatus.BLOCKED) {
            throw IllegalArgumentException("Job $id is not blocked")
        }

        val currentUser = authenticatedUserProvider.currentUser()
        val blockActivity = jobActivityService.findLastBlockActivity(id)

        val isBlocker = blockActivity.changedBy.userId == currentUser.userId
        val isOutletAdmin = currentUser.role == UserRole.ADMIN &&
                (currentUser.outlet == null || currentUser.outlet?.outletId == job.outlet.outletId)

        if (!isBlocker && !isOutletAdmin) {
            throw AccessDeniedException(
                "Only the user who blocked this job or an admin from the same outlet can unblock it"
            )
        }

        job.status = blockActivity.fromStatus
        job.lastModification = LocalDateTime.now()
        val saved = jobRepository.save(job)

        jobActivityService.record(saved, JobStatus.BLOCKED, blockActivity.fromStatus, currentUser)

        return saved.toResponse()
    }

    fun delete(id: UUID) {
        if (!jobRepository.existsById(id)) throw NotFoundException("Job $id not found")
        jobRepository.deleteById(id)
    }

    private fun findById(id: UUID): JobEntity =
        jobRepository.findById(id).orElseThrow { NotFoundException("Job $id not found") }
}
