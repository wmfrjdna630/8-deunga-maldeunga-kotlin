package com.team8.backend.domain.bid.controller;

import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.bid.dto.MyBidResponse;
import com.team8.backend.domain.bid.service.BidService;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import com.team8.backend.global.security.CustomUserDetails;
import com.team8.backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static com.team8.backend.domain.user.entity.UserRole.ROLE_USER;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BidQueryControllerTest { // 💡 IntegrationTest 상속 제거 (Mocking 기반이므로)

    @Autowired MockMvc mockMvc;

    @MockitoBean BidService bidService;
    @MockitoBean JwtProvider jwtProvider;

    private static final Long USER_ID    = 2L;
    private static final Long AUCTION_ID = 1L;

    @Nested
    @DisplayName("GET /api/bids/me")
    class GetMyBids {

        @Test
        @DisplayName("GET /api/bids/me는 로그인 사용자의 입찰 내역을 PageResponse로 반환한다")
        void 로그인_사용자의_입찰_내역을_page_response로_반환한다() throws Exception {
            // Given: USER_ID(2)가 마지막 입찰자인 경우(true)와 아닌 경우(false)
            List<MyBidResponse> bids = List.of(
                    sampleMyBidResponse(1L, AUCTION_ID, 2000L, true),
                    sampleMyBidResponse(2L, 20L, 3000L, false)
            );
            given(bidService.getMyBids(USER_ID, 0, 10))
                    .willReturn(new PageImpl<>(bids, PageRequest.of(0, 10), 2));

            mockMvc.perform(get("/api/bids/me")
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andDo(print())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.content").isArray())
                    .andExpect(jsonPath("$.result.content.length()").value(2))
                    .andExpect(jsonPath("$.result.page").value(0))
                    .andExpect(jsonPath("$.result.size").value(10))
                    .andExpect(jsonPath("$.result.totalElements").value(2))
                    .andExpect(jsonPath("$.result.totalPages").value(1))
                    .andExpect(jsonPath("$.result.hasNext").value(false))
                    // PageResponse 내부 content에 내 입찰 내역이 정상적으로 담기는지 검증합니다.
                    .andExpect(jsonPath("$.result.content[0].myBidPrice").value(2000))
                    // isWinning 대신 lastBidderId로 현재 최고 입찰자 여부를 검증합니다.
                    .andExpect(jsonPath("$.result.content[0].lastBidderId").value(USER_ID))
                    .andExpect(jsonPath("$.result.content[1].lastBidderId").value(3L));
        }

        @Test
        @DisplayName("GET /api/bids/me는 page와 size 파라미터를 Service에 전달한다")
        void page와_size_파라미터를_service에_전달한다() throws Exception {
            List<MyBidResponse> bids = List.of(sampleMyBidResponse(3L, 30L, 4000L, true));
            given(bidService.getMyBids(USER_ID, 1, 1))
                    .willReturn(new PageImpl<>(bids, PageRequest.of(1, 1), 3));

            mockMvc.perform(get("/api/bids/me")
                            .param("page", "1")
                            .param("size", "1")
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.content.length()").value(1))
                    .andExpect(jsonPath("$.result.page").value(1))
                    .andExpect(jsonPath("$.result.size").value(1))
                    .andExpect(jsonPath("$.result.totalElements").value(3))
                    .andExpect(jsonPath("$.result.totalPages").value(3))
                    .andExpect(jsonPath("$.result.hasNext").value(true));
        }

        @Test
        @DisplayName("GET /api/bids/me는 조회 결과가 없으면 빈 PageResponse를 반환한다")
        void 조회_결과가_없으면_빈_page_response를_반환한다() throws Exception {
            given(bidService.getMyBids(USER_ID, 0, 10))
                    .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/bids/me")
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.content").isArray())
                    .andExpect(jsonPath("$.result.content.length()").value(0));
        }

        @Test
        @DisplayName("GET /api/bids/me page가 음수이면 400 응답을 반환한다")
        void page가_음수이면_400을_반환한다() throws Exception {
            given(bidService.getMyBids(eq(USER_ID), eq(-1), eq(10)))
                    .willThrow(new CustomException(ErrorCode.INVALID_REQUEST));

            mockMvc.perform(get("/api/bids/me")
                            .param("page", "-1")
                            .param("size", "10")
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("400-1"));
        }

        @Test
        @DisplayName("GET /api/bids/me size가 0이면 400 응답을 반환한다")
        void size가_0이면_400을_반환한다() throws Exception {
            given(bidService.getMyBids(eq(USER_ID), eq(0), eq(0)))
                    .willThrow(new CustomException(ErrorCode.INVALID_REQUEST));

            mockMvc.perform(get("/api/bids/me")
                            .param("page", "0")
                            .param("size", "0")
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("400-1"));
        }
    }

    @Nested
    @DisplayName("GET /api/bids/me/{auctionId} - 특정 경매 내 입찰 이력")
    class GetMyBidHistory {

        @Test
        @DisplayName("정상 조회 → 200 OK, 이력 반환")
        void success() throws Exception {
            List<MyBidResponse> history = List.of(
                    sampleMyBidResponse(3L, AUCTION_ID, 2000L, true),
                    sampleMyBidResponse(4L, AUCTION_ID, 1500L, false)
            );
            given(bidService.getMyBidHistory(USER_ID, AUCTION_ID)).willReturn(history);

            mockMvc.perform(get("/api/bids/me/{auctionId}", AUCTION_ID)
                            .with(user(mockUserDetails(USER_ID)))
                            .with(csrf()))
                    .andDo(print())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.length()").value(2))
                    .andExpect(jsonPath("$.result[0].myBidPrice").value(2000))
                    .andExpect(jsonPath("$.result[1].myBidPrice").value(1500));
        }
    }

    // ═══════════════════════════════════════════════
    // 헬퍼 메서드
    // ═══════════════════════════════════════════════
    private MyBidResponse sampleMyBidResponse(Long bidId, Long auctionId,
                                              Long bidPrice, boolean isWinning) {
        return new MyBidResponse(
                bidId,
                auctionId,
                "테스트 경매",
                "https://example.com/image.jpg",
                bidPrice,
                bidPrice, // currentPrice
                AuctionStatus.ONGOING,
                1L, // sellerId
                "seller",
                LocalDateTime.now(),
                LocalDateTime.now().plusHours(1),
                isWinning ? USER_ID : 3L // 💡 USER_ID(2)면 승리 중인 것으로 설정
        );
    }

    private CustomUserDetails mockUserDetails(Long userId) {
        return new CustomUserDetails(userId, "user@test.com", ROLE_USER, "nickname");
    }
}
