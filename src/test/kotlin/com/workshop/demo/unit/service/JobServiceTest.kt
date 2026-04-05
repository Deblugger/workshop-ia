package com.workshop.demo.unit.service

import com.workshop.demo.dto.BlockJobRequest
import com.workshop.demo.dto.JobRequest
import com.workshop.demo.dto.JobUpdateRequest
import com.workshop.demo.entity.*
import com.workshop.demo.exception.NotFoundException
import com.workshop.demo.repository.JobRepository
import com.workshop.demo.security.AuthenticatedUserProvider
import com.workshop.demo.service.*
import io.mockk.*
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.security.access.AccessDeniedException
import java.time.LocalDateTime
import java.util.Optional
import java.util.UUID

class JobServiceTest {

    private val jobRepository: JobRepository = mockk()
    private val outletService: OutletService = mockk()
    private val userService: UserService = mockk()
    private val vehicleService: VehicleService = mockk()
    private val notificationClient: NotificationClient = mockk(relaxed = true)
    private val jobActivityService: JobActivityService = mockk(relaxed = true)
    private val authenticatedUserProvider: AuthenticatedUserProvider = mockk()

    private val jobService = JobService(
        jobRepository, outletService, userService, vehicleService,
        notificationClient, jobActivityService, authenticatedUserProvider
    )

    private val outletId: UUID = UUID.randomUUID()
    private val jobId: UUID = UUID.randomUUID()
    private val outlet = OutletEntity(outletId = outletId, name = "Workshop A")
    private val vehicle = VehicleEntity(fin = "VIN12345678901234", licensePlate = "XY-001")
    private val testJob = JobEntity(
        jobId = jobId,
        outlet = outlet,
        vehicle = vehicle,
        acceptanceDate = LocalDateTime.now(),
        lastModification = LocalDateTime.now(),
        status = JobStatus.PENDING
    )

    @Test
    fun `getById returns job when found`() {
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)

        val result = jobService.getById(jobId)

        assertThat(result.jobId).isEqualTo(jobId)
        assertThat(result.status).isEqualTo(JobStatus.PENDING)
    }

    @Test
    fun `getById throws NotFoundException when not found`() {
        val randomId = UUID.randomUUID()
        every { jobRepository.findById(randomId) } returns Optional.empty()

        assertThatThrownBy { jobService.getById(randomId) }
            .isInstanceOf(NotFoundException::class.java)
    }

    @Test
    fun `create validates outlet externally and saves job`() {
        val currentUser = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val request = JobRequest(outletId = outletId, vehicleFin = "VIN12345678901234")
        every { authenticatedUserProvider.currentUser() } returns currentUser
        every { outletService.findOrCreateFromExternal(outletId, currentUser.userId) } returns outlet
        every { vehicleService.findEntityByFin("VIN12345678901234") } returns vehicle
        every { jobRepository.save(any()) } returns testJob

        val result = jobService.create(request)

        assertThat(result.outletId).isEqualTo(outletId)
        assertThat(result.status).isEqualTo(JobStatus.PENDING)
        verify { outletService.findOrCreateFromExternal(outletId, currentUser.userId) }
    }

    @Test
    fun `update sends notification when status changes to COMPLETED`() {
        val completedJob = JobEntity(jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.COMPLETED)
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)
        every { jobRepository.save(any()) } returns completedJob

        jobService.update(jobId, JobUpdateRequest(status = JobStatus.COMPLETED))

        verify { notificationClient.notifyJobStatusChange(jobId, JobStatus.COMPLETED) }
    }

    @Test
    fun `update sends notification when status changes to CANCELLED`() {
        val cancelledJob = JobEntity(jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.CANCELLED)
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)
        every { jobRepository.save(any()) } returns cancelledJob

        jobService.update(jobId, JobUpdateRequest(status = JobStatus.CANCELLED))

        verify { notificationClient.notifyJobStatusChange(jobId, JobStatus.CANCELLED) }
    }

    @Test
    fun `update does not send notification when status transitions to intermediate state`() {
        val inProgressJob = JobEntity(jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.IN_PROGRESS)
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)
        every { jobRepository.save(any()) } returns inProgressJob

        jobService.update(jobId, JobUpdateRequest(status = JobStatus.IN_PROGRESS))

        verify(exactly = 0) { notificationClient.notifyJobStatusChange(any(), any()) }
    }

    @Test
    fun `update does not send notification when status is unchanged`() {
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)
        every { jobRepository.save(any()) } returns testJob

        jobService.update(jobId, JobUpdateRequest(status = JobStatus.PENDING))

        verify(exactly = 0) { notificationClient.notifyJobStatusChange(any(), any()) }
    }

    @Test
    fun `delete removes job`() {
        every { jobRepository.existsById(jobId) } returns true
        every { jobRepository.deleteById(jobId) } returns Unit

        jobService.delete(jobId)

        verify { jobRepository.deleteById(jobId) }
    }

    @Test
    fun `delete throws NotFoundException when job does not exist`() {
        val randomId = UUID.randomUUID()
        every { jobRepository.existsById(randomId) } returns false

        assertThatThrownBy { jobService.delete(randomId) }
            .isInstanceOf(NotFoundException::class.java)
    }

    // ─── Block / Unblock tests ──────────────────────────────────────

    @Test
    fun `blockJob changes status to BLOCKED and records activity`() {
        val user = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        every { authenticatedUserProvider.currentUser() } returns user
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)
        every { jobRepository.save(any()) } answers { firstArg() }

        val result = jobService.blockJob(jobId, BlockJobRequest(reason = "Waiting for parts"))

        assertThat(result.status).isEqualTo(JobStatus.BLOCKED)
        verify { jobActivityService.record(any(), JobStatus.PENDING, JobStatus.BLOCKED, user, "Waiting for parts") }
    }

    @Test
    fun `blockJob throws when job is already blocked`() {
        testJob.status = JobStatus.BLOCKED
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)

        assertThatThrownBy { jobService.blockJob(jobId, BlockJobRequest(reason = "reason")) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("already blocked")
    }

    @Test
    fun `blockJob throws AccessDeniedException when user is from different outlet`() {
        val otherOutlet = OutletEntity(outletId = UUID.randomUUID(), name = "Other Outlet")
        val user = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = otherOutlet
        )
        every { authenticatedUserProvider.currentUser() } returns user
        every { jobRepository.findById(jobId) } returns Optional.of(testJob)

        assertThatThrownBy { jobService.blockJob(jobId, BlockJobRequest(reason = "reason")) }
            .isInstanceOf(AccessDeniedException::class.java)
            .hasMessageContaining("own outlet")
    }

    @Test
    fun `unblockJob restores previous status when called by blocker`() {
        val user = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val blockedJob = JobEntity(
            jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.BLOCKED
        )
        val blockActivity = JobActivityEntity(
            job = blockedJob, fromStatus = JobStatus.IN_PROGRESS, toStatus = JobStatus.BLOCKED,
            changedBy = user, reason = "parts"
        )
        every { authenticatedUserProvider.currentUser() } returns user
        every { jobRepository.findById(jobId) } returns Optional.of(blockedJob)
        every { jobActivityService.findLastBlockActivity(jobId) } returns blockActivity
        every { jobRepository.save(any()) } answers { firstArg() }

        val result = jobService.unblockJob(jobId)

        assertThat(result.status).isEqualTo(JobStatus.IN_PROGRESS)
    }

    @Test
    fun `unblockJob allowed for outlet admin even if not the blocker`() {
        val blocker = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val admin = AppUserEntity(
            userId = UUID.randomUUID(), name = "Admin", username = "admin1",
            password = "pass", role = UserRole.ADMIN, outlet = outlet
        )
        val blockedJob = JobEntity(
            jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.BLOCKED
        )
        val blockActivity = JobActivityEntity(
            job = blockedJob, fromStatus = JobStatus.PENDING, toStatus = JobStatus.BLOCKED,
            changedBy = blocker, reason = "parts"
        )
        every { authenticatedUserProvider.currentUser() } returns admin
        every { jobRepository.findById(jobId) } returns Optional.of(blockedJob)
        every { jobActivityService.findLastBlockActivity(jobId) } returns blockActivity
        every { jobRepository.save(any()) } answers { firstArg() }

        val result = jobService.unblockJob(jobId)

        assertThat(result.status).isEqualTo(JobStatus.PENDING)
    }

    @Test
    fun `unblockJob denied for non-blocker non-admin user`() {
        val blocker = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech1", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val otherUser = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech2", username = "tech2",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val blockedJob = JobEntity(
            jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.BLOCKED
        )
        val blockActivity = JobActivityEntity(
            job = blockedJob, fromStatus = JobStatus.PENDING, toStatus = JobStatus.BLOCKED,
            changedBy = blocker, reason = "parts"
        )
        every { authenticatedUserProvider.currentUser() } returns otherUser
        every { jobRepository.findById(jobId) } returns Optional.of(blockedJob)
        every { jobActivityService.findLastBlockActivity(jobId) } returns blockActivity

        assertThatThrownBy { jobService.unblockJob(jobId) }
            .isInstanceOf(AccessDeniedException::class.java)
    }

    @Test
    fun `unblockJob denied for admin from different outlet`() {
        val otherOutlet = OutletEntity(outletId = UUID.randomUUID(), name = "Other")
        val blocker = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = outlet
        )
        val adminOtherOutlet = AppUserEntity(
            userId = UUID.randomUUID(), name = "Admin", username = "admin2",
            password = "pass", role = UserRole.ADMIN, outlet = otherOutlet
        )
        val blockedJob = JobEntity(
            jobId = jobId, outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.BLOCKED
        )
        val blockActivity = JobActivityEntity(
            job = blockedJob, fromStatus = JobStatus.PENDING, toStatus = JobStatus.BLOCKED,
            changedBy = blocker, reason = "parts"
        )
        every { authenticatedUserProvider.currentUser() } returns adminOtherOutlet
        every { jobRepository.findById(jobId) } returns Optional.of(blockedJob)
        every { jobActivityService.findLastBlockActivity(jobId) } returns blockActivity

        assertThatThrownBy { jobService.unblockJob(jobId) }
            .isInstanceOf(AccessDeniedException::class.java)
    }

    @Test
    fun `unblockJob throws when job is not blocked`() {
        every { jobRepository.findById(jobId) } returns Optional.of(testJob) // status is PENDING

        assertThatThrownBy { jobService.unblockJob(jobId) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("not blocked")
    }

    // ─── Disabled outlet tests ──────────────────────────────────────

    @Test
    fun `create throws IllegalArgumentException when outlet is disabled`() {
        val disabledOutlet = OutletEntity(outletId = outletId, name = "Closed Workshop", disabled = true)
        val currentUser = AppUserEntity(
            userId = UUID.randomUUID(), name = "Tech", username = "tech1",
            password = "pass", role = UserRole.TECHNICIAN, outlet = disabledOutlet
        )
        every { authenticatedUserProvider.currentUser() } returns currentUser
        every { outletService.findOrCreateFromExternal(outletId, currentUser.userId) } returns disabledOutlet

        assertThatThrownBy { jobService.create(JobRequest(outletId = outletId, vehicleFin = "VIN12345678901234")) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("disabled")
    }

    @Test
    fun `closeJobsForOutlet sets all non-CLOSED jobs to CLOSED`() {
        val job1 = JobEntity(jobId = UUID.randomUUID(), outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.PENDING)
        val job2 = JobEntity(jobId = UUID.randomUUID(), outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.IN_PROGRESS)
        every { jobRepository.findAllByOutletOutletId(outletId) } returns listOf(job1, job2)
        every { jobRepository.saveAll(any<List<JobEntity>>()) } answers { firstArg() }

        jobService.closeJobsForOutlet(outletId)

        assertThat(job1.status).isEqualTo(JobStatus.CLOSED)
        assertThat(job2.status).isEqualTo(JobStatus.CLOSED)
        verify { jobRepository.saveAll(match<List<JobEntity>> { it.size == 2 }) }
    }

    @Test
    fun `closeJobsForOutlet skips jobs that are already CLOSED`() {
        val openJob = JobEntity(jobId = UUID.randomUUID(), outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.PENDING)
        val alreadyClosed = JobEntity(jobId = UUID.randomUUID(), outlet = outlet, vehicle = vehicle,
            acceptanceDate = LocalDateTime.now(), lastModification = LocalDateTime.now(),
            status = JobStatus.CLOSED)
        every { jobRepository.findAllByOutletOutletId(outletId) } returns listOf(openJob, alreadyClosed)
        every { jobRepository.saveAll(any<List<JobEntity>>()) } answers { firstArg() }

        jobService.closeJobsForOutlet(outletId)

        verify { jobRepository.saveAll(match<List<JobEntity>> { it.size == 1 && it[0] == openJob }) }
    }

    @Test
    fun `closeJobsForOutlet does nothing when outlet has no jobs`() {
        every { jobRepository.findAllByOutletOutletId(outletId) } returns emptyList()

        jobService.closeJobsForOutlet(outletId)

        verify(exactly = 0) { jobRepository.saveAll(any<List<JobEntity>>()) }
    }
}
