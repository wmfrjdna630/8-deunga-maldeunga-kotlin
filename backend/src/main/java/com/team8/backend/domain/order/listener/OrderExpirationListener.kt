package com.team8.backend.domain.order.listener

import com.team8.backend.domain.order.queue.OrderDelayQueueManager.Companion.ORDER_PAYMENT_TIMEOUT_QUEUE
import com.team8.backend.domain.order.queue.OrderDelayQueueManager.Companion.ORDER_SHIPPING_TIMEOUT_QUEUE
import com.team8.backend.domain.order.service.OrderService
import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.redisson.api.RBlockingQueue
import org.redisson.api.RDelayedQueue
import org.redisson.api.RMap
import org.redisson.api.RedissonClient
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Suppress("DEPRECATION")
@Component
@ConditionalOnProperty(name = ["app.worker.order.enabled"], havingValue = "true", matchIfMissing = true)
class OrderExpirationListener(
    private val redissonClient: RedissonClient,
    private val orderServiceProvider: ObjectProvider<OrderService>,
) {
    private lateinit var paymentWorkerThread: Thread
    private lateinit var shippingWorkerThread: Thread
    private lateinit var executorService: ExecutorService

    // DelayedQueue 레퍼런스를 필드로 유지하여 transfer task 가비지 컬렉션 방지
    private lateinit var paymentDelayedQueue: RDelayedQueue<Long>
    private lateinit var shippingDelayedQueue: RDelayedQueue<Long>

    @PostConstruct
    fun init() {
        // 병렬 처리를 위한 스레드 풀 (결제/출고 공용)
        executorService = Executors.newFixedThreadPool(10)

        val paymentBlockingQueue = redissonClient.getBlockingQueue<Long>(ORDER_PAYMENT_TIMEOUT_QUEUE)
        paymentDelayedQueue = redissonClient.getDelayedQueue(paymentBlockingQueue)

        val shippingBlockingQueue = redissonClient.getBlockingQueue<Long>(ORDER_SHIPPING_TIMEOUT_QUEUE)
        shippingDelayedQueue = redissonClient.getDelayedQueue(shippingBlockingQueue)

        // 1. 결제 타임아웃 감시 워커
        paymentWorkerThread =
            Thread {
                val retryMap = redissonClient.getMap<Long, Int>("order:payment_retry_count")
                log.info("[Order] 결제 타임아웃 감시 워커 시작 (병렬 모드)")

                runWorker(
                    blockingQueue = paymentBlockingQueue,
                    delayedQueue = paymentDelayedQueue,
                    retryMap = retryMap,
                    type = "payment",
                    debugTag = "DEBUG-PAYMENT",
                ) { orderId ->
                    orderServiceProvider.ifAvailable { it.handlePaymentTimeout(orderId) }
                }
            }.apply {
                name = "Order-Payment-Worker"
                isDaemon = true
                start()
            }

        // 2. 미출고 타임아웃 감시 워커
        shippingWorkerThread =
            Thread {
                val retryMap = redissonClient.getMap<Long, Int>("order:shipping_retry_count")
                log.info("[Order] 미출고 타임아웃 감시 워커 시작 (병렬 모드)")

                runWorker(
                    blockingQueue = shippingBlockingQueue,
                    delayedQueue = shippingDelayedQueue,
                    retryMap = retryMap,
                    type = "shipping",
                    debugTag = "DEBUG-SHIPPING",
                ) { orderId ->
                    orderServiceProvider.ifAvailable { it.handleShippingTimeout(orderId) }
                }
            }.apply {
                name = "Order-Worker"
                isDaemon = true
                start()
            }
    }

    private fun runWorker(
        blockingQueue: RBlockingQueue<Long>,
        delayedQueue: RDelayedQueue<Long>,
        retryMap: RMap<Long, Int>,
        type: String,
        debugTag: String,
        action: (Long) -> Unit,
    ) {
        while (!Thread.currentThread().isInterrupted) {
            try {
                val orderId = blockingQueue.take()
                println("=== [$debugTag] Took orderId: $orderId from queue ===")
                log.info("[Order] $type 타임아웃 감지 - 주문 ID: $orderId")

                executorService.submit {
                    try {
                        action(orderId)
                        val message = if (type == "payment") "결제 타임아웃 취소 처리 완료" else "미출고 강제 취소 처리 완료"
                        log.info("[Order] 주문 ${orderId}번 $message")
                        retryMap.remove(orderId)
                    } catch (e: Exception) {
                        handleRetry(orderId, type, retryMap, delayedQueue)
                    }
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
        }
    }

    private fun handleRetry(
        orderId: Long,
        type: String,
        retryMap: RMap<Long, Int>,
        delayedQueue: RDelayedQueue<Long>,
    ) {
        val currentRetry = retryMap.getOrDefault(orderId, 0)

        if (currentRetry < 3) {
            val nextRetry = currentRetry + 1
            retryMap[orderId] = nextRetry
            log.warn("[Order] 주문 ${orderId}번 $type 타임아웃 처리 실패 (재시도 $nextRetry/3): 10초 뒤 재시도")

            try {
                delayedQueue.offer(orderId, 10, TimeUnit.SECONDS)
            } catch (re: Exception) {
                log.error("[Order] 재시도 큐 등록 중 오류 발생: ${re.message}")
            }
        } else {
            log.error("[Order] 주문 ${orderId}번 $type 타임아웃 최종 실패 (최대 재시도 3회 초과)")
            retryMap.remove(orderId)
        }
    }

    @PreDestroy
    fun shutdown() {
        if (::paymentWorkerThread.isInitialized) paymentWorkerThread.interrupt()
        if (::shippingWorkerThread.isInitialized) shippingWorkerThread.interrupt()
        if (::executorService.isInitialized) {
            executorService.shutdown()
            try {
                if (!executorService.awaitTermination(20, TimeUnit.SECONDS)) {
                    executorService.shutdownNow()
                }
            } catch (e: InterruptedException) {
                executorService.shutdownNow()
            }
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(OrderExpirationListener::class.java)
    }
}
