package com.team8.backend.domain.bid.event

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import com.team8.backend.domain.order.service.PortOneService
import java.time.LocalDateTime
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.mockito.BDDMockito.then
import org.mockito.BDDMockito.willThrow
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import software.amazon.awssdk.services.s3.S3Client

/**
 * 스프링 컨텍스트 안에서 BidEventListener가 실제 주입되는
 * BidPushPublisher 빈과 잘 연결되는지 검증합니다.
 *
 * RealtimeBidPushPublisher 등으로 구현체가 변경되어도
 * "publish를 호출한다"는 계약은 유지되어야 합니다.
 */
@SpringBootTest
@ActiveProfiles("test")
internal class BidEventListenerTest {
    @MockitoBean
    private lateinit var portOneService: PortOneService

    @MockitoBean
    private lateinit var s3Client: S3Client

    @Autowired
    private lateinit var bidEventListener: BidEventListener

    @MockitoBean
    private lateinit var bidPushPublisher: BidPushPublisher

    private lateinit var sampleEvent: BidEvent

    @BeforeEach
    fun setUp() {
        sampleEvent =
            BidEvent(
                auctionId = 10L,
                bidPrice = 2000L,
                bidderId = 2L,
                bidedAt = LocalDateTime.now().toString(),
                nickname = "사용자22",
            )
    }

    @Test
    @DisplayName("BidEvent 수신 → BidPushPublisher.publish 호출")
    fun handle_sendsToBidPushPublisher() {
        bidEventListener.handle(sampleEvent)

        org.awaitility.Awaitility
            .await()
            .atMost(java.time.Duration.ofSeconds(2))
            .untilAsserted {
                then(bidPushPublisher)
                    .should(org.mockito.Mockito.atLeastOnce())
                    .publish(sampleEvent)
            }
    }

    @Test
    @DisplayName("서로 다른 auctionId는 각각 publish 호출")
    fun handle_differentAuctionIds_separatePublish() {
        val event1 =
            BidEvent(
                auctionId = 10L,
                bidPrice = 2000L,
                bidderId = 2L,
                bidedAt = LocalDateTime.now().toString(),
                nickname = "사용자22",
            )

        val event2 =
            BidEvent(
                auctionId = 20L,
                bidPrice = 3000L,
                bidderId = 3L,
                bidedAt = LocalDateTime.now().toString(),
                nickname = "사용자22",
            )

        bidEventListener.handle(event1)
        bidEventListener.handle(event2)

        org.awaitility.Awaitility
            .await()
            .atMost(java.time.Duration.ofSeconds(2))
            .untilAsserted {
                then(bidPushPublisher).should(org.mockito.Mockito.atLeastOnce()).publish(event1)
                then(bidPushPublisher).should(org.mockito.Mockito.atLeastOnce()).publish(event2)
            }
    }

    @Test
    @DisplayName("publish 중 예외 발생 시 예외를 삼키고 정상 종료")
    fun handle_whenPublishFails_doesNotThrow() {
        willThrow(RuntimeException("push error"))
            .given(bidPushPublisher)
            .publish(sampleEvent)

        assertDoesNotThrow {
            bidEventListener.handle(sampleEvent)
        }
    }
}
