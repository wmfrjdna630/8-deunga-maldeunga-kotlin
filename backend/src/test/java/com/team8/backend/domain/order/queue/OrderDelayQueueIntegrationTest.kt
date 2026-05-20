package com.team8.backend.domain.order.queue

import com.team8.backend.domain.order.service.OrderService
import java.time.Duration
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.Mockito.atLeastOnce
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.redisson.api.RedissonClient
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = ["app.worker.order.enabled=true"])
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS) // 🔥 스레드 간섭 방지
class OrderDelayQueueIntegrationTest {
    @Autowired
    private lateinit var orderDelayQueueManager: OrderDelayQueueManager

    @Autowired
    private lateinit var redissonClient: RedissonClient

    @MockitoBean
    private lateinit var orderService: OrderService

    @BeforeEach
    fun clearRedis() {
        val paymentQueue = redissonClient.getBlockingQueue<Long>(OrderDelayQueueManager.ORDER_PAYMENT_TIMEOUT_QUEUE)
        paymentQueue.clear()
        redissonClient.getDelayedQueue(paymentQueue).clear()

        val shippingQueue = redissonClient.getBlockingQueue<Long>(OrderDelayQueueManager.ORDER_SHIPPING_TIMEOUT_QUEUE)
        shippingQueue.clear()
        redissonClient.getDelayedQueue(shippingQueue).clear()
    }

    @Test
    @DisplayName("결제 타임아웃 예약이 정상적으로 실행되어야 한다")
    fun paymentTimeoutTest() {
        val orderId = System.currentTimeMillis()
        val delaySeconds = 1L

        // when
        orderDelayQueueManager.reservePaymentTimeout(orderId, delaySeconds)

        // then
        await()
            .atMost(Duration.ofSeconds(5))
            .untilAsserted {
                verify(orderService, atLeastOnce()).handlePaymentTimeout(orderId)
            }
    }

    @Test
    @DisplayName("미출고 타임아웃 예약이 정상적으로 실행되어야 한다")
    fun shippingTimeoutTest() {
        val orderId = System.currentTimeMillis() + 1
        val delaySeconds = 1L

        // when
        orderDelayQueueManager.reserveShippingTimeout(orderId, delaySeconds)

        // then
        await()
            .atMost(Duration.ofSeconds(5))
            .untilAsserted {
                verify(orderService, atLeastOnce()).handleShippingTimeout(orderId)
            }
    }

    @Test
    @DisplayName("타임아웃 취소 시 실행되지 않아야 한다")
    fun cancelTimeoutTest() {
        val orderId = System.currentTimeMillis() + 2
        val delaySeconds = 1L

        // when
        orderDelayQueueManager.reservePaymentTimeout(orderId, delaySeconds)
        orderDelayQueueManager.cancelPaymentTimeout(orderId)

        // then
        Thread.sleep(2000)
        verify(orderService, never()).handlePaymentTimeout(orderId)
    }
}
