package com.team8.backend.domain.order.queue

import java.util.concurrent.TimeUnit
import org.redisson.api.RBlockingQueue
import org.redisson.api.RDelayedQueue
import org.redisson.api.RedissonClient
import org.springframework.stereotype.Component

@Suppress("DEPRECATION")
@Component
class OrderDelayQueueManager(
    private val redissonClient: RedissonClient,
) {
    // 결제 타임아웃 큐 (NOT_PAID)
    private fun getPaymentQueues(): Pair<RBlockingQueue<Long>, RDelayedQueue<Long>> {
        val blockingQueue = redissonClient.getBlockingQueue<Long>(ORDER_PAYMENT_TIMEOUT_QUEUE)
        val delayedQueue = redissonClient.getDelayedQueue(blockingQueue)
        return Pair(blockingQueue, delayedQueue)
    }

    // 결제 타임아웃 예약
    fun reservePaymentTimeout(
        orderId: Long,
        delaySeconds: Long,
    ) {
        val (_, delayedQueue) = getPaymentQueues()
        delayedQueue.offer(orderId, delaySeconds, TimeUnit.SECONDS)
    }

    // 결제 타임아웃 취소
    fun cancelPaymentTimeout(orderId: Long) {
        val (_, delayedQueue) = getPaymentQueues()
        delayedQueue.remove(orderId)
    }

    // 미출고 타임아웃 큐 (NOT_DELIVERED)
    private fun getShippingQueues(): Pair<RBlockingQueue<Long>, RDelayedQueue<Long>> {
        val blockingQueue = redissonClient.getBlockingQueue<Long>(ORDER_SHIPPING_TIMEOUT_QUEUE)
        val delayedQueue = redissonClient.getDelayedQueue(blockingQueue)
        return Pair(blockingQueue, delayedQueue)
    }

    // 미출고 타임아웃 예약
    fun reserveShippingTimeout(
        orderId: Long,
        delaySeconds: Long,
    ) {
        val (_, delayedQueue) = getShippingQueues()
        delayedQueue.offer(orderId, delaySeconds, TimeUnit.SECONDS)
    }

    // 미출고 타임아웃 취소
    fun cancelShippingTimeout(orderId: Long) {
        val (_, delayedQueue) = getShippingQueues()
        delayedQueue.remove(orderId)
    }

    companion object {
        // 타임아웃 처리를 위한 Redis 큐 이름
        const val ORDER_PAYMENT_TIMEOUT_QUEUE = "order:payment_timeout_queue"
        const val ORDER_SHIPPING_TIMEOUT_QUEUE = "order:shipping_timeout_queue"
    }
}
