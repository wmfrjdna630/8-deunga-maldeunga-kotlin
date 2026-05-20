package com.team8.backend.global.sse

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.security.anonymousToken.AnonymousAccessLimitService
import com.team8.backend.global.security.anonymousToken.AnonymousService
import jakarta.servlet.http.Cookie
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.Mockito.reset
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder
import software.amazon.awssdk.services.s3.S3Client

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("AuctionSseController 통합 테스트")
internal class AuctionSseControllerIntegrationTest {
    @MockitoBean
    lateinit var portOneService: PortOneService

    // S3 Bean 생성 에러 방지
    @MockitoBean
    lateinit var s3Client: S3Client

    @MockitoBean
    lateinit var anonymousService: AnonymousService

    @MockitoBean
    lateinit var accessLimitService: AnonymousAccessLimitService

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var registry: AuctionSseEmitterRegistry

    @Autowired
    lateinit var auctionSsePublisher: AuctionSsePublisher

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()

        registry.clear()

        reset(
            anonymousService,
            accessLimitService,
        )
    }
    // TODO: redis 컨테이너 연결 시 활성화
//    @Test
//    @DisplayName("SSE 연결 요청 시 emitter 저장")
//    fun connectSse() {
//        mockMvc.perform(get("/api/sse/auction/1"))
//            .andExpect(status().isOk())
//
//        assertThat(registry.get(1L)).isNotEmpty()
//    }

    @Test
    @DisplayName("이벤트 발생 시 모든 emitter에 전송")
    fun broadcastToMultipleClients() {
        val event = AuctionEvent(auctionId = 1L)
        val emitter1 = mock<SseEmitter>()
        val emitter2 = mock<SseEmitter>()
        val emitter3 = mock<SseEmitter>()

        registry.save(1L, emitter1)
        registry.save(1L, emitter2)
        registry.save(1L, emitter3)

        auctionSsePublisher.publish(1L, auctionClosed(event))

        verify(emitter1).send(any<SseEventBuilder>())
        verify(emitter2).send(any<SseEventBuilder>())
        verify(emitter3).send(any<SseEventBuilder>())
    }

    @Test
    @DisplayName("비로그인 사용자는 anon token 생성")
    fun createAnonymousTokenWhenGuest() {
        whenever(
            anonymousService.getOrCreateAnonymousToken(
                any(),
                any(),
            ),
        ).thenReturn("anon-token")

        whenever(
            anonymousService.extractAnonymousId(
                "anon-token",
            ),
        ).thenReturn("fingerprint-ip-client")

        mockMvc
            .get("/api/sse/auction/1") {
                cookie(Cookie("anon_token", "temp"))
            }.andExpect {
                status { isOk() }
            }

        verify(anonymousService, times(1))
            .getOrCreateAnonymousToken(any(), any())

        verify(anonymousService, times(1))
            .extractAnonymousId("anon-token")

        verify(accessLimitService, times(1))
            .validateRequest("fingerprint-ip-client")

        verify(accessLimitService, times(1))
            .increaseSseConnection("fingerprint-ip-client")
    }

    @Test
    @DisplayName("로그인 사용자는 anon token 생성 안함")
    fun doNotCreateAnonymousTokenWhenLoggedIn() {
        val authentication =
            UsernamePasswordAuthenticationToken(
                "member1",
                null,
                emptyList(),
            )

        SecurityContextHolder
            .getContext()
            .authentication = authentication

        mockMvc
            .get("/api/sse/auction/1")
            .andExpect {
                status { isOk() }
            }

        verify(anonymousService, never())
            .getOrCreateAnonymousToken(any(), any())

        verify(anonymousService, never())
            .extractAnonymousId(any())

        verify(accessLimitService, times(1))
            .validateRequest("member1")

        verify(accessLimitService, times(1))
            .increaseSseConnection("member1")
    }

    @Test
    @DisplayName("요청 제한 초과 시 예외 발생")
    fun throwExceptionWhenRequestLimitExceeded() {
        whenever(
            anonymousService.getOrCreateAnonymousToken(
                any(),
                any(),
            ),
        ).thenReturn("anon-token")

        whenever(
            anonymousService.extractAnonymousId(
                "anon-token",
            ),
        ).thenReturn("fingerprint-ip-client")

        whenever(
            accessLimitService.validateRequest(
                "fingerprint-ip-client",
            ),
        ).thenThrow(
            RuntimeException("요청 제한 초과"),
        )

        mockMvc
            .get("/api/sse/auction/1")
            .andExpect {
                status { ErrorCode.ANONYMOUS_REQUEST_LIMIT_EXCEEDED.code }
            }

        verify(accessLimitService, times(1))
            .validateRequest("fingerprint-ip-client")

        // 제한 초과 시 연결 증가 호출 안됨
        verify(accessLimitService, never())
            .increaseSseConnection(any())

        // emitter 저장도 안됨
        assertThat(registry.get(1L)).isEmpty()
    }

    @Test
    @DisplayName("토큰 생성 횟수 초과 시 예외 발생")
    fun throwExceptionWhenTokenCreationLimitExceeded() {
        whenever(
            anonymousService.getOrCreateAnonymousToken(
                any(),
                any(),
            ),
        ).thenThrow(
            RuntimeException("토큰 생성 횟수 초과"),
        )

        mockMvc
            .get("/api/sse/auction/1")
            .andExpect {
                status { ErrorCode.ANONYMOUS_TOKEN_CREATION_LIMIT_EXCEEDED.code }
            }

        verify(anonymousService, times(1))
            .getOrCreateAnonymousToken(any(), any())

        // 토큰 생성 실패했으므로 이후 로직 실행 안됨
        verify(accessLimitService, never())
            .validateRequest(any())

        verify(accessLimitService, never())
            .increaseSseConnection(any())

        assertThat(registry.get(1L)).isEmpty()
    }

    @Test
    @DisplayName("SSE 연결 수 초과 시 예외 발생")
    fun throwExceptionWhenSseConnectionLimitExceeded() {
        whenever(
            anonymousService.getOrCreateAnonymousToken(
                any(),
                any(),
            ),
        ).thenReturn("anon-token")

        whenever(
            anonymousService.extractAnonymousId(
                "anon-token",
            ),
        ).thenReturn("fingerprint-ip-client")

        whenever(
            accessLimitService.increaseSseConnection(
                "fingerprint-ip-client",
            ),
        ).thenThrow(
            RuntimeException("SSE 연결 초과"),
        )

        mockMvc
            .get("/api/sse/auction/1")
            .andExpect {
                status { ErrorCode.SSE_CONNECTION_LIMIT_EXCEEDED.code }
            }

        verify(accessLimitService, times(1))
            .validateRequest("fingerprint-ip-client")

        verify(accessLimitService, times(1))
            .increaseSseConnection("fingerprint-ip-client")

        // emitter 저장 안됨
        assertThat(registry.get(1L)).isEmpty()
    }
}
