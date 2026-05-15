package com.team8.backend.global.sse;

import com.team8.backend.domain.order.service.PortOneService;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import software.amazon.awssdk.services.s3.S3Client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("AuctionSseController 통합 테스트")
class AuctionSseControllerIntegrationTest {

    @MockitoBean
    private PortOneService portOneService;

    // S3 Bean 생성 에러 방지
    @MockitoBean
    private S3Client s3Client;

    // sse 연결요청이 들어왔을때,
    // 해당 auction에 구독이 되었는지 확인

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuctionSseEmitterRegistry registry;

    @Autowired
    private AuctionSsePublisher auctionSsePublisher;

    @Test
    @DisplayName("SSE 연결 요청 시 emitter 저장")
    void connectSse() throws Exception {

        mockMvc.perform(get("/api/sse/auction/1"))
                .andExpect(status().isOk());

        assertThat(registry.get(1L)).isNotEmpty();
    }

    @Test
    @DisplayName("이벤트 발생 시 모든 emitter에 전송")
    void broadcastToMultipleClients() throws Exception {

        SseEmitter emitter1 = mock(SseEmitter.class);
        SseEmitter emitter2 = mock(SseEmitter.class);
        SseEmitter emitter3 = mock(SseEmitter.class);

        registry.save(1L, emitter1);
        registry.save(1L, emitter2);
        registry.save(1L, emitter3);

        AuctionRealtimeEvent event =
                AuctionRealtimeEvent.auctionClosed(1L);

        auctionSsePublisher.publish(1L, event);

        verify(emitter1).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter2).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter3).send(any(SseEmitter.SseEventBuilder.class));
    }
}