package com.team8.backend.domain.auction.queue

import com.team8.backend.domain.auction.facade.AuctionFacadeImpl
import java.time.Duration
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.atLeastOnce
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.kotlin.whenever
import org.redisson.api.RedissonClient
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = ["app.worker.auction.enabled=true"])
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RedisDelayQueueIntegrationTest {
    @Autowired
    private lateinit var auctionDelayQueueManager: AuctionDelayQueueManager

    @Autowired
    private lateinit var redissonClient: RedissonClient

    @MockitoBean
    private lateinit var auctionFacade: AuctionFacadeImpl

    @org.junit.jupiter.api.BeforeEach
    fun clearRedis() {
        redissonClient.getBlockingQueue<Long>(AuctionDelayQueueManager.AUCTION_CLOSE_QUEUE).clear()
        redissonClient
            .getDelayedQueue(
                redissonClient.getBlockingQueue<Long>(AuctionDelayQueueManager.AUCTION_CLOSE_QUEUE),
            ).clear()
        redissonClient.getMap<Long, Int>("auction:close_retry_count").clear()
    }

    @Test
    @DisplayName("경매 마감 예약이 정상적으로 Redis에 등록되고 지정된 시간 후에 실행되어야 한다")
    fun auctionDelayQueueTest() {
        // given
        val auctionId = System.currentTimeMillis()
        val delaySeconds = 1L

        whenever(auctionFacade.closeAuction(anyLong())).thenAnswer {
            println("=== Mock closeAuction called for ID: ${it.arguments[0]} ===")
        }

        // when
        auctionDelayQueueManager.reserveAuctionClose(auctionId, delaySeconds)

        // then
        await()
            .atMost(Duration.ofSeconds(15))
            .untilAsserted {
                verify(auctionFacade, atLeastOnce()).closeAuction(auctionId)
            }
    }

    @Test
    @DisplayName("경매 마감 예약을 취소하면 시간이 지나도 실행되지 않아야 한다")
    fun auctionCancelTest() {
        // given
        val auctionId = System.currentTimeMillis() + 100
        val delaySeconds = 1L

        // when
        auctionDelayQueueManager.reserveAuctionClose(auctionId, delaySeconds)
        auctionDelayQueueManager.cancelAuctionClose(auctionId)

        // then
        Thread.sleep(3000)
        verify(auctionFacade, never()).closeAuction(auctionId)
    }
}
