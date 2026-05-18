package com.team8.backend.domain.bid.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.dto.BidResponse
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.global.security.JwtProvider
import java.time.LocalDateTime
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultHandlers.print
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
internal class BidControllerTest {
    @Autowired
    lateinit var mockMvc: MockMvc

    @MockitoBean
    lateinit var bidService: BidService

    @MockitoBean
    lateinit var jwtProvider: JwtProvider

    private val objectMapper =
        ObjectMapper()
            .registerModule(JavaTimeModule())

    @Nested
    @DisplayName("POST /api/auctions/bids - 입찰 생성")
    inner class CreateBid {
        @Test
        @DisplayName("정상 입찰 → 200 OK")
        fun success() {
            val request =
                BidRequest(
                    AUCTION_ID,
                    2000L,
                )

            val response =
                BidResponse(
                    AUCTION_ID,
                    2000L,
                    USER_ID,
                    LocalDateTime.now(),
                    NICKNAME,
                )

            given(
                bidService.createBid(
                    USER_ID,
                    request,
                ),
            ).willReturn(response)

            mockMvc
                .perform(
                    post("/api/auctions/bids")
                        .with(csrf())
                        .with(user(mockUserDetails()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)),
                ).andDo(print())
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.result.auctionId").value(AUCTION_ID))
                .andExpect(jsonPath("$.result.bidPrice").value(2000))
        }
    }

    @Nested
    @DisplayName("GET 입찰 목록")
    inner class GetAuctionBids {
        @Test
        @DisplayName("성공적으로 목록을 조회한다")
        fun success() {
            val bids =
                listOf(
                    BidResponse(
                        AUCTION_ID,
                        2000L,
                        2L,
                        LocalDateTime.now(),
                        NICKNAME,
                    ),
                    BidResponse(
                        AUCTION_ID,
                        1500L,
                        3L,
                        LocalDateTime.now(),
                        NICKNAME,
                    ),
                )

            given(
                bidService.getAuctionBids(AUCTION_ID),
            ).willReturn(bids)

            mockMvc
                .perform(
                    get("/api/auctions/{auctionId}/bids", AUCTION_ID)
                        .with(user(mockUserDetails())),
                ).andDo(print())
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.result.length()").value(2))
        }
    }

    private fun mockUserDetails() =
        CustomUserDetails(
            USER_ID,
            "user@test.com",
            UserRole.ROLE_USER,
            NICKNAME,
        )

    companion object {
        private const val USER_ID = 2L
        private const val AUCTION_ID = 10L
        private const val NICKNAME = "사용자22"
    }
}
