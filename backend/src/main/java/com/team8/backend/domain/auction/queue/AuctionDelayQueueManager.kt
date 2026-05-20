package com.team8.backend.domain.auction.queue

import java.util.concurrent.TimeUnit
import org.redisson.api.RedissonClient
import org.springframework.stereotype.Component

@Suppress("DEPRECATION")
@Component
class AuctionDelayQueueManager(
    private val redissonClient: RedissonClient,
) {
    private fun getQueues() =
        Pair(
            redissonClient.getBlockingQueue<Long>(AUCTION_CLOSE_QUEUE),
            redissonClient.getDelayedQueue(redissonClient.getBlockingQueue<Long>(AUCTION_CLOSE_QUEUE)),
        )

    // 경매 마감 처리 예약
    fun reserveAuctionClose(
        auctionId: Long,
        delaySeconds: Long,
    ) {
        val (_, delayedQueue) = getQueues()
        delayedQueue.offer(auctionId, delaySeconds, TimeUnit.SECONDS)
    }

    // 경매 마감 시간 연장 (기존 예약 취소 후 재등록)
    fun extendAuctionClose(
        auctionId: Long,
        newDelaySeconds: Long,
    ) {
        val (_, delayedQueue) = getQueues()
        delayedQueue.remove(auctionId) // 기존 예약 취소
        delayedQueue.offer(auctionId, newDelaySeconds, TimeUnit.SECONDS) // 새로운 마감 시간으로 재등록
    }

    // 경매 마감 예약 취소
    fun cancelAuctionClose(auctionId: Long) {
        val (_, delayedQueue) = getQueues()
        delayedQueue.remove(auctionId)
    }

    companion object {
        const val AUCTION_CLOSE_QUEUE = "auction:close_timeout_queue"
    }
}
