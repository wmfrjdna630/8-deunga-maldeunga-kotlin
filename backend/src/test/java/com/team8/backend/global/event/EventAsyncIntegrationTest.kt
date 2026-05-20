package com.team8.backend.global.event

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import java.time.Duration
import java.time.LocalDateTime
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.Mockito.atLeastOnce
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.then
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.transaction.annotation.Transactional
import software.amazon.awssdk.services.s3.S3Client

@SpringBootTest
@ActiveProfiles("test")
@Import(EventAsyncIntegrationTest.EventTestConfig::class)
class EventAsyncIntegrationTest {
    @MockitoBean
    private lateinit var bidPushPublisher: BidPushPublisher

    @MockitoBean
    private lateinit var realtimeBroadcaster: RealtimeBroadcaster

    @MockitoBean
    private lateinit var portOneService: PortOneService

    @MockitoBean
    private lateinit var s3Client: S3Client

    @Autowired
    private lateinit var testService: TestTransactionalService

    @Test
    @DisplayName("입찰 이벤트 발행 시 비동기로 리스너가 호출되어야 한다")
    fun bidEvent_shouldBeProcessedAsynchronously() {
        val event = BidEvent(1L, 1000L, 1L, LocalDateTime.now().toString(), "tester")
        testService.publishEventWithTransaction(event)

        await()
            .atMost(Duration.ofSeconds(3))
            .untilAsserted {
                then(bidPushPublisher).should(atLeastOnce()).publish(any())
            }
    }

    @Test
    @DisplayName("경매 종료 이벤트 발행 시 비동기로 리스너가 호출되어야 한다")
    fun auctionEvent_shouldBeProcessedAsynchronously() {
        val event = AuctionEvent(1L)
        testService.publishEventWithTransaction(event)

        await()
            .atMost(Duration.ofSeconds(3))
            .untilAsserted {
                then(realtimeBroadcaster).should(atLeastOnce()).broadcast(eq(1L), any())
            }
    }

    @TestConfiguration
    class EventTestConfig {
        @Bean
        fun testTransactionalService(eventPublisher: ApplicationEventPublisher): TestTransactionalService =
            TestTransactionalService(eventPublisher)
    }

    open class TestTransactionalService(
        private val eventPublisher: ApplicationEventPublisher,
    ) {
        @Transactional
        open fun publishEventWithTransaction(event: Any) {
            eventPublisher.publishEvent(event)
        }
    }
}
