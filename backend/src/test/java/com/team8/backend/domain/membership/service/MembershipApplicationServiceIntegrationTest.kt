package com.team8.backend.domain.membership.service

import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest
import com.team8.backend.domain.membership.dto.response.MembershipApplicationSummaryResponse
import com.team8.backend.domain.membership.dto.response.MembershipApplyResponse
import com.team8.backend.domain.membership.entity.MembershipApplication
import com.team8.backend.domain.membership.entity.MembershipStatus
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MembershipApplicationServiceIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var membershipApplicationService: MembershipApplicationService

    @Autowired
    private lateinit var membershipApplicationRepository: MembershipApplicationRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var user: User
    private lateinit var admin: User
    private lateinit var userDetails: CustomUserDetails
    private lateinit var adminDetails: CustomUserDetails

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        user = userRepository.save(User.create("membership-user@test.com", "pw", "user", "Seoul"))
        admin = userRepository.save(User.createAdmin("membership-admin@test.com", "pw", "admin", "Seoul"))
        userDetails = CustomUserDetails(user.userId!!, user.email, UserRole.ROLE_USER, user.nickname)
        adminDetails = CustomUserDetails(admin.userId!!, admin.email, UserRole.ROLE_ADMIN, admin.nickname)
    }

    @Test
    @WithMockUser(roles = ["USER"])
    @DisplayName("사용자가 블루체크를 신청하면 PENDING 상태 신청이 생성된다")
    fun `사용자가 블루체크를 신청하면 pending 상태 신청이 생성된다`() {
        // when
        val response: MembershipApplyResponse = membershipApplicationService.apply(userDetails)

        // then
        val application =
            membershipApplicationRepository
                .findById(response.applicationId!!)
                .orElseThrow()
        assertThat(application.user.userId).isEqualTo(user.userId)
        assertThat(application.status).isEqualTo(MembershipStatus.PENDING)
        assertThat(application.requestedAt).isNotNull()
    }

    @Test
    @WithMockUser(roles = ["USER"])
    @DisplayName("이미 PENDING 신청이 있으면 중복 신청이 막힌다")
    fun `이미 pending 신청이 있으면 중복 신청이 막힌다`() {
        // given
        // PENDING 신청이 남아 있는 동안에는 사용자가 같은 권한을 반복 신청할 수 없습니다.
        membershipApplicationService.apply(userDetails)

        // when & then
        assertThatThrownBy { membershipApplicationService.apply(userDetails) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.ALREADY_APPLIED)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("관리자가 승인하면 신청 상태가 APPROVED로 변경되고 사용자에게 SELLER 권한이 부여된다")
    fun `관리자가 승인하면 approved로 변경되고 seller 권한이 부여된다`() {
        // given
        val application = savePendingApplication(user)

        // when
        val response: MembershipApplicationSummaryResponse =
            membershipApplicationService.review(
                application.id!!,
                MembershipReviewRequest(MembershipStatus.APPROVED, null),
                adminDetails,
            )

        // then
        val reviewed = membershipApplicationRepository.findById(application.id!!).orElseThrow()
        val reviewedUser = userRepository.findById(user.userId!!).orElseThrow()

        assertThat(response.status).isEqualTo(MembershipStatus.APPROVED)
        assertThat(reviewed.status).isEqualTo(MembershipStatus.APPROVED)
        assertThat(reviewed.reason).isNull()
        assertThat(reviewed.reviewedBy).isEqualTo(admin.userId)
        assertThat(reviewed.reviewedAt).isNotNull()
        // 승인 처리는 신청 이력 업데이트와 사용자 SELLER 권한 부여가 함께 완료되어야 합니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isTrue()
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("관리자가 거절하면 신청 상태가 REJECTED로 변경되고 거절 사유가 저장된다")
    fun `관리자가 거절하면 rejected로 변경되고 거절 사유가 저장된다`() {
        // given
        val application = savePendingApplication(user)
        val reason = "판매자 조건 미충족"

        // when
        val response: MembershipApplicationSummaryResponse =
            membershipApplicationService.review(
                application.id!!,
                MembershipReviewRequest(MembershipStatus.REJECTED, reason),
                adminDetails,
            )

        // then
        val reviewed = membershipApplicationRepository.findById(application.id!!).orElseThrow()
        val reviewedUser = userRepository.findById(user.userId!!).orElseThrow()

        assertThat(response.status).isEqualTo(MembershipStatus.REJECTED)
        assertThat(reviewed.status).isEqualTo(MembershipStatus.REJECTED)
        assertThat(reviewed.reason).isEqualTo(reason)
        assertThat(reviewed.reviewedBy).isEqualTo(admin.userId)
        assertThat(reviewed.reviewedAt).isNotNull()
        // 거절된 신청은 사유만 남기고 사용자 권한은 변경하지 않습니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isFalse()
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("이미 처리된 신청을 다시 처리하면 INVALID_APPLICATION_STATE 예외가 발생한다")
    fun `이미 처리된 신청을 다시 처리하면 invalid application state 예외가 발생한다`() {
        // given
        val application = savePendingApplication(user)
        membershipApplicationService.review(
            application.id!!,
            MembershipReviewRequest(MembershipStatus.APPROVED, null),
            adminDetails,
        )

        // when & then
        assertThatThrownBy {
            membershipApplicationService.review(
                application.id!!,
                MembershipReviewRequest(MembershipStatus.REJECTED, "재심사"),
                adminDetails,
            )
        }.isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_APPLICATION_STATE)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("없는 신청 ID를 처리하면 RESOURCE_NOT_FOUND 예외가 발생한다")
    fun `없는 신청 id를 처리하면 resource not found 예외가 발생한다`() {
        // when & then
        assertThatThrownBy {
            membershipApplicationService.review(
                999_999L,
                MembershipReviewRequest(MembershipStatus.APPROVED, null),
                adminDetails,
            )
        }.isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("거절 사유가 비어 있으면 INVALID_REQUEST 예외가 발생한다")
    fun `거절 사유가 비어 있으면 invalid request 예외가 발생한다`() {
        // given
        val application = savePendingApplication(user)

        // when & then
        assertThatThrownBy {
            membershipApplicationService.review(
                application.id!!,
                MembershipReviewRequest(MembershipStatus.REJECTED, " "),
                adminDetails,
            )
        }.isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    @DisplayName("리뷰 상태가 PENDING이면 INVALID_REQUEST 예외가 발생한다")
    fun `리뷰 상태가 pending이면 invalid request 예외가 발생한다`() {
        // given
        val application = savePendingApplication(user)

        // when & then
        assertThatThrownBy {
            membershipApplicationService.review(
                application.id!!,
                MembershipReviewRequest(MembershipStatus.PENDING, null),
                adminDetails,
            )
        }.isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    private fun savePendingApplication(applicant: User): MembershipApplication =
        membershipApplicationRepository.save(
            MembershipApplication(applicant, LocalDateTime.of(2026, 1, 1, 12, 0)),
        )
}
