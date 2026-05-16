package com.team8.backend.domain.membership.service;

import com.team8.backend.domain.membership.dto.request.MembershipReviewRequest;
import com.team8.backend.domain.membership.dto.response.MembershipApplicationSummaryResponse;
import com.team8.backend.domain.membership.dto.response.MembershipApplyResponse;
import com.team8.backend.domain.membership.entity.MembershipApplication;
import com.team8.backend.domain.membership.entity.MembershipStatus;
import com.team8.backend.domain.membership.repository.MembershipApplicationRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.entity.UserPermission;
import com.team8.backend.domain.user.entity.UserRole;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import com.team8.backend.global.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MembershipApplicationServiceIntegrationTest {

    @Autowired private MembershipApplicationService membershipApplicationService;
    @Autowired private MembershipApplicationRepository membershipApplicationRepository;
    @Autowired private UserRepository userRepository;

    private User user;
    private User admin;
    private CustomUserDetails userDetails;
    private CustomUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        membershipApplicationRepository.deleteAll();
        userRepository.deleteAll();

        user = userRepository.save(User.create("membership-user@test.com", "pw", "user", "Seoul"));
        admin = userRepository.save(User.createAdmin("membership-admin@test.com", "pw", "admin", "Seoul"));
        userDetails = new CustomUserDetails(user.getUserId(), user.getEmail(), UserRole.ROLE_USER, user.getNickname());
        adminDetails = new CustomUserDetails(admin.getUserId(), admin.getEmail(), UserRole.ROLE_ADMIN, admin.getNickname());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("사용자가 블루체크를 신청하면 PENDING 상태 신청이 생성된다")
    void 사용자가_블루체크를_신청하면_pending_상태_신청이_생성된다() {
        // when
        MembershipApplyResponse response = membershipApplicationService.apply(userDetails);

        // then
        MembershipApplication application = membershipApplicationRepository.findById(response.getApplicationId())
                .orElseThrow();
        assertThat(application.getUser().getUserId()).isEqualTo(user.getUserId());
        assertThat(application.getStatus()).isEqualTo(MembershipStatus.PENDING);
        assertThat(application.getRequestedAt()).isNotNull();
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("이미 PENDING 신청이 있으면 중복 신청이 막힌다")
    void 이미_pending_신청이_있으면_중복_신청이_막힌다() {
        // given
        // PENDING 신청이 남아 있는 동안에는 사용자가 같은 권한을 반복 신청할 수 없습니다.
        membershipApplicationService.apply(userDetails);

        // when & then
        assertThatThrownBy(() -> membershipApplicationService.apply(userDetails))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.ALREADY_APPLIED);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("관리자가 승인하면 신청 상태가 APPROVED로 변경되고 사용자에게 SELLER 권한이 부여된다")
    void 관리자가_승인하면_approved로_변경되고_seller_권한이_부여된다() {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when
        MembershipApplicationSummaryResponse response = membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.APPROVED, null),
                adminDetails
        );

        // then
        MembershipApplication reviewed = membershipApplicationRepository.findById(application.getId()).orElseThrow();
        User reviewedUser = userRepository.findById(user.getUserId()).orElseThrow();

        assertThat(response.getStatus()).isEqualTo(MembershipStatus.APPROVED);
        assertThat(reviewed.getStatus()).isEqualTo(MembershipStatus.APPROVED);
        assertThat(reviewed.getReason()).isNull();
        assertThat(reviewed.getReviewedBy()).isEqualTo(admin.getUserId());
        assertThat(reviewed.getReviewedAt()).isNotNull();
        // 승인 처리는 신청 이력 업데이트와 사용자 SELLER 권한 부여가 함께 완료되어야 합니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isTrue();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("관리자가 거절하면 신청 상태가 REJECTED로 변경되고 거절 사유가 저장된다")
    void 관리자가_거절하면_rejected로_변경되고_거절_사유가_저장된다() {
        // given
        MembershipApplication application = savePendingApplication(user);
        String reason = "판매자 조건 미충족";

        // when
        MembershipApplicationSummaryResponse response = membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.REJECTED, reason),
                adminDetails
        );

        // then
        MembershipApplication reviewed = membershipApplicationRepository.findById(application.getId()).orElseThrow();
        User reviewedUser = userRepository.findById(user.getUserId()).orElseThrow();

        assertThat(response.getStatus()).isEqualTo(MembershipStatus.REJECTED);
        assertThat(reviewed.getStatus()).isEqualTo(MembershipStatus.REJECTED);
        assertThat(reviewed.getReason()).isEqualTo(reason);
        assertThat(reviewed.getReviewedBy()).isEqualTo(admin.getUserId());
        assertThat(reviewed.getReviewedAt()).isNotNull();
        // 거절된 신청은 사유만 남기고 사용자 권한은 변경하지 않습니다.
        assertThat(reviewedUser.hasPermission(UserPermission.SELLER)).isFalse();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("이미 처리된 신청을 다시 처리하면 INVALID_APPLICATION_STATE 예외가 발생한다")
    void 이미_처리된_신청을_다시_처리하면_invalid_application_state_예외가_발생한다() {
        // given
        MembershipApplication application = savePendingApplication(user);
        membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.APPROVED, null),
                adminDetails
        );

        // when & then
        assertThatThrownBy(() -> membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.REJECTED, "재심사"),
                adminDetails
        ))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_APPLICATION_STATE);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("없는 신청 ID를 처리하면 RESOURCE_NOT_FOUND 예외가 발생한다")
    void 없는_신청_id를_처리하면_resource_not_found_예외가_발생한다() {
        // when & then
        assertThatThrownBy(() -> membershipApplicationService.review(
                999_999L,
                new MembershipReviewRequest(MembershipStatus.APPROVED, null),
                adminDetails
        ))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("거절 사유가 비어 있으면 INVALID_REQUEST 예외가 발생한다")
    void 거절_사유가_비어_있으면_invalid_request_예외가_발생한다() {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when & then
        assertThatThrownBy(() -> membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.REJECTED, " "),
                adminDetails
        ))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("리뷰 상태가 PENDING이면 INVALID_REQUEST 예외가 발생한다")
    void 리뷰_상태가_pending이면_invalid_request_예외가_발생한다() {
        // given
        MembershipApplication application = savePendingApplication(user);

        // when & then
        assertThatThrownBy(() -> membershipApplicationService.review(
                application.getId(),
                new MembershipReviewRequest(MembershipStatus.PENDING, null),
                adminDetails
        ))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    private MembershipApplication savePendingApplication(User applicant) {
        return membershipApplicationRepository.save(
                new MembershipApplication(applicant, LocalDateTime.of(2026, 1, 1, 12, 0))
        );
    }
}
