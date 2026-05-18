package com.team8.backend.domain.membership.entity

import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "membership_application")
class MembershipApplication(
    user: User,
    requestedAt: LocalDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User = user
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: MembershipStatus = MembershipStatus.PENDING
        protected set

    var reason: String? = null
        protected set

    @Column(name = "requested_at", nullable = false)
    var requestedAt: LocalDateTime = requestedAt
        protected set

    @Column(name = "reviewed_at")
    var reviewedAt: LocalDateTime? = null
        protected set

    @Column(name = "reviewed_by")
    var reviewedBy: Long? = null
        protected set

    fun approve(
        reviewerId: Long?,
        reviewedAt: LocalDateTime?,
    ) {
        validatePending()
        this.status = MembershipStatus.APPROVED
        this.reason = null
        this.reviewedBy = reviewerId
        this.reviewedAt = reviewedAt
    }

    fun reject(
        reviewerId: Long?,
        reviewedAt: LocalDateTime?,
        reason: String?,
    ) {
        validatePending()
        if (reason == null || reason.isBlank()) {
            throw CustomException(ErrorCode.INVALID_REQUEST)
        }
        this.status = MembershipStatus.REJECTED
        this.reason = reason
        this.reviewedBy = reviewerId
        this.reviewedAt = reviewedAt
    }

    private fun validatePending() {
        if (status != MembershipStatus.PENDING) {
            throw CustomException(ErrorCode.INVALID_APPLICATION_STATE)
        }
    }
}
