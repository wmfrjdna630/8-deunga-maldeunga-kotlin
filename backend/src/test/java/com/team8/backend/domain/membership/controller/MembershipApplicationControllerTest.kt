package com.team8.backend.domain.membership.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest
import com.team8.backend.domain.membership.entity.MembershipApplication
import com.team8.backend.domain.membership.entity.MembershipStatus
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MembershipApplicationControllerTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var membershipApplicationRepository: MembershipApplicationRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private val objectMapper = ObjectMapper()

    private lateinit var user: User
    private lateinit var admin: User
    private lateinit var userDetails: CustomUserDetails
    private lateinit var adminDetails: CustomUserDetails

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        user = userRepository.save(User.create("membership-api-user@test.com", "pw", "user", "Seoul"))
        admin = userRepository.save(User.createAdmin("membership-api-admin@test.com", "pw", "admin", "Seoul"))
        userDetails = CustomUserDetails(user.userId!!, user.email, UserRole.ROLE_USER, user.nickname)
        adminDetails = CustomUserDetails(admin.userId!!, admin.email, UserRole.ROLE_ADMIN, admin.nickname)
    }

    @Test
    @DisplayName("POST /api/membership/apply 요청 시 PENDING 신청을 생성한다")
    fun `블루체크 신청 api는 pending 신청을 생성한다`() {
        mockMvc
            .perform(
                post("/api/membership/apply")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.applicationId").isNumber())

        val application = membershipApplicationRepository.findAll().first()
        assertThat(application.user.userId).isEqualTo(user.userId)
        assertThat(application.status).isEqualTo(MembershipStatus.PENDING)
    }

    @Test
    @DisplayName("POST /api/membership/apply 요청 시 이미 PENDING 신청이 있으면 400을 반환한다")
    fun `이미 pending 신청이 있으면 신청 api는 400을 반환한다`() {
        // given
        // 이미 심사 대기 중인 신청이 있으면 중복 신청을 막는 정책을 검증합니다.
        savePendingApplication(user)

        // when & then
        mockMvc
            .perform(
                post("/api/membership/apply")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("400-3"))
    }

    @Test
    @DisplayName("GET /api/membership 요청 시 관리자는 신청 목록을 최신순으로 조회한다")
    fun `관리자는 신청 목록을 최신순으로 조회한다`() {
        // given
        savePendingApplication(user, LocalDateTime.of(2026, 1, 1, 12, 0))
        val secondUser = userRepository.save(User.create("membership-api-second@test.com", "pw", "second", "Busan"))
        savePendingApplication(secondUser, LocalDateTime.of(2026, 1, 2, 12, 0))

        // when & then
        mockMvc
            .perform(
                get("/api/membership")
                    .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(2))
            .andExpect(jsonPath("$.result[0].userId").value(secondUser.userId))
            .andExpect(jsonPath("$.result[1].userId").value(user.userId))
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 승인 요청 시 APPROVED로 변경하고 SELLER 권한을 부여한다")
    fun `승인 api는 approved로 변경하고 seller 권한을 부여한다`() {
        // given
        val application = savePendingApplication(user)

        // when & then
        mockMvc
            .perform(
                patch("/api/membership/{id}", application.id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            MembershipReviewRequest(MembershipStatus.APPROVED, null),
                        ),
                    ).with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.applicationId").value(application.id))
            .andExpect(jsonPath("$.result.status").value("APPROVED"))
            .andExpect(jsonPath("$.result.reviewedBy").value(admin.userId))

        val reviewed = membershipApplicationRepository.findById(application.id!!).orElseThrow()
        val reviewedUser = userRepository.findById(user.userId!!).orElseThrow()
        assertThat(reviewed.status).isEqualTo(MembershipStatus.APPROVED)
        // 승인 시 신청 상태 변경뿐 아니라 판매자 권한 부여까지 하나의 흐름으로 보장해야 합니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isTrue()
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 거절 요청 시 REJECTED로 변경하고 사유를 저장한다")
    fun `거절 api는 rejected로 변경하고 사유를 저장한다`() {
        // given
        val application = savePendingApplication(user)
        val reason = "정보 부족"

        // when & then
        mockMvc
            .perform(
                patch("/api/membership/{id}", application.id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            MembershipReviewRequest(MembershipStatus.REJECTED, reason),
                        ),
                    ).with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.applicationId").value(application.id))
            .andExpect(jsonPath("$.result.status").value("REJECTED"))
            .andExpect(jsonPath("$.result.reason").value(reason))
            .andExpect(jsonPath("$.result.reviewedBy").value(admin.userId))

        val reviewed = membershipApplicationRepository.findById(application.id!!).orElseThrow()
        val reviewedUser = userRepository.findById(user.userId!!).orElseThrow()
        assertThat(reviewed.status).isEqualTo(MembershipStatus.REJECTED)
        assertThat(reviewed.reason).isEqualTo(reason)
        // 거절은 판매자 권한을 부여하지 않는 것이 핵심 정책입니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isFalse()
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 없는 신청 ID 요청 시 404를 반환한다")
    fun `없는 신청 id 요청은 404를 반환한다`() {
        mockMvc
            .perform(
                patch("/api/membership/{id}", 999_999L)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            MembershipReviewRequest(MembershipStatus.APPROVED, null),
                        ),
                    ).with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("404-1"))
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} status=PENDING 요청 시 400을 반환한다")
    fun `pending 상태 리뷰 요청은 400을 반환한다`() {
        // given
        val application = savePendingApplication(user)

        // when & then
        mockMvc
            .perform(
                patch("/api/membership/{id}", application.id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            MembershipReviewRequest(MembershipStatus.PENDING, null),
                        ),
                    ).with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("400-1"))
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 거절 사유가 비어 있으면 400을 반환한다")
    fun `거절 사유가 비어 있으면 400을 반환한다`() {
        // given
        val application = savePendingApplication(user)

        // when & then
        mockMvc
            .perform(
                patch("/api/membership/{id}", application.id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            MembershipReviewRequest(MembershipStatus.REJECTED, ""),
                        ),
                    ).with(SecurityMockMvcRequestPostProcessors.user(adminDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("400-1"))
    }

    private fun savePendingApplication(applicant: User): MembershipApplication =
        savePendingApplication(applicant, LocalDateTime.of(2026, 1, 1, 12, 0))

    private fun savePendingApplication(
        applicant: User,
        requestedAt: LocalDateTime,
    ): MembershipApplication = membershipApplicationRepository.save(MembershipApplication(applicant, requestedAt))
}
