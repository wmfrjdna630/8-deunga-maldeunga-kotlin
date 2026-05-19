package com.team8.backend.e2e

import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest
import com.team8.backend.domain.membership.dto.response.MembershipApplicationSummaryResponse
import com.team8.backend.domain.membership.dto.response.MembershipApplyResponse
import com.team8.backend.domain.membership.entity.MembershipStatus
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.dto.response.UserMeResponse
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.response.ApiResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.client.RestTestClient

@Suppress("ktlint:standard:class-naming")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
class AdminLoginToRolePermissionE2E_Donghyeok(
    @Autowired private val restTestClient: RestTestClient,
    @Autowired private val userRepository: UserRepository,
    @Autowired private val membershipApplicationRepository: MembershipApplicationRepository,
    @Autowired private val refreshTokenSessionRepository: RefreshTokenSessionRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
) {
    @BeforeEach
    fun setUp() {
        refreshTokenSessionRepository.deleteAll()
        membershipApplicationRepository.deleteAll()
        userRepository.deleteAll()

        val encodedPassword = passwordEncoder.encode(PASSWORD)!!
        userRepository.save(User.create(USER_EMAIL, encodedPassword, "user", "Seoul"))
        userRepository.save(User.createAdmin(ADMIN_EMAIL, encodedPassword, "admin", "Seoul"))
    }

    @Test
    fun `관리자는 블루체크 신청을 승인해 사용자에게 판매자 권한을 부여한다`() {
        val userToken = login(USER_EMAIL)
        val applicationId = applyMembership(userToken)
        val adminToken = login(ADMIN_EMAIL)

        val applicationsResponse =
            restTestClient
                .get()
                .uri("/api/membership")
                .headers { headers ->
                    headers.setBearerAuth(adminToken)
                }.exchange()
                .expectStatus()
                .isOk
                .expectBody(
                    object :
                        ParameterizedTypeReference<
                            ApiResponse<List<MembershipApplicationSummaryResponse>>,
                        >() {},
                ).returnResult()
                .responseBody

        val application = applicationsResponse!!.result!!.first { it.applicationId == applicationId }
        assertEquals(MembershipStatus.PENDING, application.status)

        val reviewResponse =
            restTestClient
                .patch()
                .uri("/api/membership/{id}", applicationId)
                .headers { headers ->
                    headers.setBearerAuth(adminToken)
                }.body(MembershipReviewRequest(MembershipStatus.APPROVED, null))
                .exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<MembershipApplicationSummaryResponse>>() {})
                .returnResult()
                .responseBody

        val reviewedApplication = reviewResponse!!.result!!
        assertEquals(applicationId, reviewedApplication.applicationId)
        assertEquals(MembershipStatus.APPROVED, reviewedApplication.status)

        val userMeResponse =
            restTestClient
                .get()
                .uri("/api/users/me")
                .headers { headers ->
                    headers.setBearerAuth(userToken)
                }.exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<UserMeResponse>>() {})
                .returnResult()
                .responseBody

        assertTrue(userMeResponse!!.result!!.permissions.contains(SELLER_PERMISSION))
    }

    private fun login(email: String): String {
        val loginResponse =
            restTestClient
                .post()
                .uri("/api/users/login")
                .body(LoginRequest(email, PASSWORD))
                .exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<LoginResponse>>() {})
                .returnResult()
                .responseBody

        return assertNotNull(loginResponse!!.result).accessToken
    }

    private fun applyMembership(accessToken: String): Long {
        val applyResponse =
            restTestClient
                .post()
                .uri("/api/membership/apply")
                .headers { headers ->
                    headers.setBearerAuth(accessToken)
                }.exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<MembershipApplyResponse>>() {})
                .returnResult()
                .responseBody

        return assertNotNull(applyResponse!!.result!!.applicationId)
    }

    companion object {
        private const val ADMIN_EMAIL = "admin-e2e-donghyeok@test.com"
        private const val USER_EMAIL = "user-e2e-donghyeok@test.com"
        private const val PASSWORD = "password123"
        private const val SELLER_PERMISSION = "SELLER"
    }
}
