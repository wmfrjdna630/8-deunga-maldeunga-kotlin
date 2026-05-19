package com.team8.backend.global.sse

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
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

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var registry: AuctionSseEmitterRegistry

    @Autowired
    lateinit var auctionSsePublisher: AuctionSsePublisher

    // redis 서버 연결돼야만 테스트 가능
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
}
