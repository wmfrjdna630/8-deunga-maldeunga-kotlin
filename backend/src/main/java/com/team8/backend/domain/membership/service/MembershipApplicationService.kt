package com.team8.backend.domain.membership.service

import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest
import com.team8.backend.domain.membership.dto.response.MembershipApplicationSummaryResponse
import com.team8.backend.domain.membership.dto.response.MembershipApplyResponse
import com.team8.backend.domain.membership.entity.MembershipApplication
import com.team8.backend.domain.membership.entity.MembershipStatus
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.CustomUserDetails
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
@Transactional(readOnly = true)
class MembershipApplicationService(
    private val membershipApplicationRepository: MembershipApplicationRepository,
    private val userRepository: UserRepository,
) {
    @PreAuthorize("hasRole('ADMIN')")
    fun getApplications(userDetails: CustomUserDetails): List<MembershipApplicationSummaryResponse> =
        membershipApplicationRepository
            .findAllByOrderByRequestedAtDesc()
            .map(MembershipApplicationSummaryResponse::from)

    @PreAuthorize("hasRole('USER')")
    @Transactional
    fun apply(userDetails: CustomUserDetails): MembershipApplyResponse {
        val userId = userDetails.userId

        val user =
            userRepository
                .findById(userId)
                .orElseThrow { CustomException(ErrorCode.USER_NOT_FOUND) }

        val hasPendingApplication =
            membershipApplicationRepository
                .existsByUser_UserIdAndStatus(userId, MembershipStatus.PENDING)

        if (hasPendingApplication) {
            throw CustomException(ErrorCode.ALREADY_APPLIED)
        }
        val application = MembershipApplication(user, LocalDateTime.now())
        val savedApplication = membershipApplicationRepository.save(application)

        return MembershipApplyResponse.of(savedApplication.id)
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    fun review(
        applicationId: Long,
        request: MembershipReviewRequest,
        userDetails: CustomUserDetails,
    ): MembershipApplicationSummaryResponse {
        val application =
            membershipApplicationRepository
                .findById(applicationId)
                .orElseThrow { CustomException(ErrorCode.RESOURCE_NOT_FOUND) }

        val reviewerId = userDetails.userId
        val reviewedAt = LocalDateTime.now()

        if (request.status == MembershipStatus.APPROVED) {
            application.approve(reviewerId, reviewedAt)
            application.user.grantPermission(UserPermission.SELLER)
        } else if (request.status == MembershipStatus.REJECTED) {
            application.reject(reviewerId, reviewedAt, request.reason)
        } else {
            throw CustomException(ErrorCode.INVALID_REQUEST)
        }

        return MembershipApplicationSummaryResponse.from(application)
    }
}
