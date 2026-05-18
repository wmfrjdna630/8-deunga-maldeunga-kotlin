package com.team8.backend.domain.membership.repository

import com.team8.backend.domain.membership.entity.MembershipApplication
import com.team8.backend.domain.membership.entity.MembershipStatus
import org.springframework.data.jpa.repository.JpaRepository

interface MembershipApplicationRepository : JpaRepository<MembershipApplication, Long> {
    fun existsByUser_UserIdAndStatus(
        userId: Long?,
        status: MembershipStatus?,
    ): Boolean

    fun findAllByOrderByRequestedAtDesc(): List<MembershipApplication>
}
