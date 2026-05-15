package com.team8.backend.domain.bid.event;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import com.team8.backend.domain.order.service.PortOneService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * 스프링 컨텍스트 안에서 {@link BidEventListener}가 실제 주입되는 {@link BidPushPublisher} 빈과
 * 잘 연결되는지 검증합니다. {@link com.team8.backend.domain.bid.event.publisher.RealtimeBidPushPublisher}로
 * 구현이 바뀌어도 이 계약(한 번의 publish)은 유지되어야 합니다.
 */
@SpringBootTest
class BidEventListenerSpringTest {

    @MockitoBean
    private PortOneService portOneService;

    @MockitoBean
    private S3Client s3Client;

    @Autowired
    private BidEventListener bidEventListener;

    @MockitoBean
    private BidPushPublisher bidPushPublisher;

    private BidEvent sampleEvent;

    @BeforeEach
    void setUp() {
        sampleEvent = new BidEvent(
                10L,
                2000L,
                2L,
                LocalDateTime.now().toString(),
                "사용자22"
        );
    }

    @Test
    @DisplayName("BidEvent 수신 → BidPushPublisher.publish 정상 호출")
    void handle_sendsToBidPushPublisher() {
        bidEventListener.handle(sampleEvent);

        verify(bidPushPublisher).publish(sampleEvent);
    }

    @Test
    @DisplayName("서로 다른 auctionId는 각각 publish로 전달")
    void handle_differentAuctionIds_separatePublish() {
        BidEvent event1 = new BidEvent(10L, 2000L, 2L, LocalDateTime.now().toString(), "사용자22");
        BidEvent event2 = new BidEvent(20L, 3000L, 3L, LocalDateTime.now().toString(), "사용자22");

        bidEventListener.handle(event1);
        bidEventListener.handle(event2);

        verify(bidPushPublisher).publish(event1);
        verify(bidPushPublisher).publish(event2);
    }

    @Test
    @DisplayName("발행 중 예외 발생 시 핸들러가 예외를 삼키고 정상 종료")
    void handle_whenPublishFails_doesNotThrow() {
        doThrow(new RuntimeException("push error"))
                .when(bidPushPublisher).publish(any());

        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> bidEventListener.handle(sampleEvent)
        );
    }
}
