package com.team8.backend.domain.membership.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest;
import com.team8.backend.domain.membership.entity.MembershipApplication;
import com.team8.backend.domain.membership.entity.MembershipStatus;
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.entity.UserPermission;
import com.team8.backend.domain.user.entity.UserRole;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MembershipApplicationControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private MembershipApplicationRepository membershipApplicationRepository;
    @Autowired private UserRepository userRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User user;
    private User admin;
    private CustomUserDetails userDetails;
    private CustomUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        membershipApplicationRepository.deleteAll();
        userRepository.deleteAll();

        user = userRepository.save(User.create("membership-api-user@test.com", "pw", "user", "Seoul"));
        admin = userRepository.save(User.createAdmin("membership-api-admin@test.com", "pw", "admin", "Seoul"));
        userDetails = new CustomUserDetails(user.getUserId(), user.getEmail(), UserRole.ROLE_USER, user.getNickname());
        adminDetails = new CustomUserDetails(admin.getUserId(), admin.getEmail(), UserRole.ROLE_ADMIN, admin.getNickname());
    }

    @Test
    @DisplayName("POST /api/membership/apply 요청 시 PENDING 신청을 생성한다")
    void 블루체크_신청_api는_pending_신청을_생성한다() throws Exception {
        mockMvc.perform(post("/api/membership/apply")
                        .with(SecurityMockMvcRequestPostProcessors.user(userDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.applicationId").isNumber());

        MembershipApplication application = membershipApplicationRepository.findAll().getFirst();
        assertThat(application.getUser().getUserId()).isEqualTo(user.getUserId());
        assertThat(application.getStatus()).isEqualTo(MembershipStatus.PENDING);
    }

    @Test
    @DisplayName("POST /api/membership/apply 요청 시 이미 PENDING 신청이 있으면 400을 반환한다")
    void 이미_pending_신청이_있으면_신청_api는_400을_반환한다() throws Exception {
        // given
        // 이미 심사 대기 중인 신청이 있으면 중복 신청을 막는 정책을 검증합니다.
        savePendingApplication(user);

        // when & then
        mockMvc.perform(post("/api/membership/apply")
                        .with(SecurityMockMvcRequestPostProcessors.user(userDetails)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("400-3"));
    }

    @Test
    @DisplayName("GET /api/membership 요청 시 관리자는 신청 목록을 최신순으로 조회한다")
    void 관리자는_신청_목록을_최신순으로_조회한다() throws Exception {
        // given
        savePendingApplication(user, LocalDateTime.of(2026, 1, 1, 12, 0));
        User secondUser = userRepository.save(User.create("membership-api-second@test.com", "pw", "second", "Busan"));
        savePendingApplication(secondUser, LocalDateTime.of(2026, 1, 2, 12, 0));

        // when & then
        mockMvc.perform(get("/api/membership")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.length()").value(2))
                .andExpect(jsonPath("$.result[0].userId").value(secondUser.getUserId()))
                .andExpect(jsonPath("$.result[1].userId").value(user.getUserId()));
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 승인 요청 시 APPROVED로 변경하고 SELLER 권한을 부여한다")
    void 승인_api는_approved로_변경하고_seller_권한을_부여한다() throws Exception {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when & then
        mockMvc.perform(patch("/api/membership/{id}", application.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MembershipReviewRequest(MembershipStatus.APPROVED, null)
                        ))
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.applicationId").value(application.getId()))
                .andExpect(jsonPath("$.result.status").value("APPROVED"))
                .andExpect(jsonPath("$.result.reviewedBy").value(admin.getUserId()));

        MembershipApplication reviewed = membershipApplicationRepository.findById(application.getId()).orElseThrow();
        User reviewedUser = userRepository.findById(user.getUserId()).orElseThrow();
        assertThat(reviewed.getStatus()).isEqualTo(MembershipStatus.APPROVED);
        // 승인 시 신청 상태 변경뿐 아니라 판매자 권한 부여까지 하나의 흐름으로 보장해야 합니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isTrue();
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 거절 요청 시 REJECTED로 변경하고 사유를 저장한다")
    void 거절_api는_rejected로_변경하고_사유를_저장한다() throws Exception {
        // given
        MembershipApplication application = savePendingApplication(user);
        String reason = "정보 부족";

        // when & then
        mockMvc.perform(patch("/api/membership/{id}", application.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MembershipReviewRequest(MembershipStatus.REJECTED, reason)
                        ))
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.applicationId").value(application.getId()))
                .andExpect(jsonPath("$.result.status").value("REJECTED"))
                .andExpect(jsonPath("$.result.reason").value(reason))
                .andExpect(jsonPath("$.result.reviewedBy").value(admin.getUserId()));

        MembershipApplication reviewed = membershipApplicationRepository.findById(application.getId()).orElseThrow();
        User reviewedUser = userRepository.findById(user.getUserId()).orElseThrow();
        assertThat(reviewed.getStatus()).isEqualTo(MembershipStatus.REJECTED);
        assertThat(reviewed.getReason()).isEqualTo(reason);
        // 거절은 판매자 권한을 부여하지 않는 것이 핵심 정책입니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isFalse();
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 없는 신청 ID 요청 시 404를 반환한다")
    void 없는_신청_id_요청은_404를_반환한다() throws Exception {
        mockMvc.perform(patch("/api/membership/{id}", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MembershipReviewRequest(MembershipStatus.APPROVED, null)
                        ))
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("404-1"));
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} status=PENDING 요청 시 400을 반환한다")
    void pending_상태_리뷰_요청은_400을_반환한다() throws Exception {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when & then
        mockMvc.perform(patch("/api/membership/{id}", application.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MembershipReviewRequest(MembershipStatus.PENDING, null)
                        ))
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("400-1"));
    }

    @Test
    @DisplayName("PATCH /api/membership/{id} 거절 사유가 비어 있으면 400을 반환한다")
    void 거절_사유가_비어_있으면_400을_반환한다() throws Exception {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when & then
        mockMvc.perform(patch("/api/membership/{id}", application.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MembershipReviewRequest(MembershipStatus.REJECTED, "")
                        ))
                        .with(SecurityMockMvcRequestPostProcessors.user(adminDetails)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("400-1"));
    }

    private MembershipApplication savePendingApplication(User applicant) {
        return savePendingApplication(applicant, LocalDateTime.of(2026, 1, 1, 12, 0));
    }

    private MembershipApplication savePendingApplication(User applicant, LocalDateTime requestedAt) {
        return membershipApplicationRepository.save(new MembershipApplication(applicant, requestedAt));
    }
}
