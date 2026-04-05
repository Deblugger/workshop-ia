package com.workshop.demo.entity

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.UUID

@Entity
@Table(name = "job_activity")
class JobActivityEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "activity_id")
    val activityId: UUID? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    val job: JobEntity,

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", nullable = false)
    val fromStatus: JobStatus,

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    val toStatus: JobStatus,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id", nullable = false)
    val changedBy: AppUserEntity,

    @Column(name = "changed_at", nullable = false)
    val changedAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "reason")
    val reason: String? = null
)
