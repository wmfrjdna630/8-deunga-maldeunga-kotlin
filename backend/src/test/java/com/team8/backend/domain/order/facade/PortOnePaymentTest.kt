package com.team8.backend.domain.order.facade

import com.team8.backend.domain.order.dto.payment.CommonPaymentInfo
import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.queue.OrderDelayQueueManager
import com.team8.backend.domain.order.repository.OrderRepository // 1. 임포트 추가
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.order.service.payment.PaymentClientStrategy
import com.team8.backend.domain.order.service.payment.PaymentStrategyFactory
import com.team8.backend.domain.order.validator.OrderPaymentValidator
import com.team8.backend.global.exception.CustomException
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.mockito.Mock
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.verify

@ExtendWith(MockitoExtension::class)
internal class PortOnePaymentTest {
    @Mock
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var paymentStrategyFactory: PaymentStrategyFactory

    @Mock
    private lateinit var paymentClientStrategy: PaymentClientStrategy

    @Mock
    private lateinit var paymentValidator: OrderPaymentValidator

    @Mock
    private lateinit var orderDelayQueueManager: OrderDelayQueueManager

    @Mock // 2. Mock 객체 선언 추가
    private lateinit var orderRepository: OrderRepository

    private lateinit var orderFacade: OrderFacade

    @BeforeEach
    fun setUp() {
        // 실제 OrderFacade 생성자의 파라미터 순서에 맞게 배치
        orderFacade =
            OrderFacade(
                orderService,
                mock(),
                mock(),
                paymentValidator,
                paymentStrategyFactory,
                mock(),
                mock(), // 7번째: AuthorityValidator
                orderDelayQueueManager,
                orderRepository, // 이제 정상적으로 참조됩니다.
            )
    }

    @Test
    @DisplayName("결제 검증 성공 - 포트원 정보와 주문 정보가 일치하면 결제가 완료된다")
    fun payOrder_success() {
        // Given
        val orderId = 1L
        val userId = 10L
        val paymentId = "imp_valid"
        val provider = PaymentProvider.PORTONE_V2
        val order = mock(Order::class.java)

        given(orderService.getOrderOrThrow(orderId)).willReturn(order)
        given(order.finalPrice).willReturn(10000L)
        given(paymentStrategyFactory.getStrategy(provider)).willReturn(paymentClientStrategy)
        given(paymentClientStrategy.getPaymentInfo(paymentId)).willReturn(
            CommonPaymentInfo(
                paymentId = paymentId,
                provider = provider,
                isPaid = true,
                paidAmount = 10000L,
            ),
        )

        // When
        orderFacade.payOrder(orderId, paymentId, provider, userId)

        // Then
        verify(orderService).processPayment(order, paymentId)
    }

    @Test
    @DisplayName("결제 검증 실패 - 결제 금액이 다르면 400-26 에러가 발생한다")
    fun payOrder_mismatch() {
        // Given
        val order = mock(Order::class.java)
        val provider = PaymentProvider.PORTONE_V2
        val paymentId = "payment_id"

        given(orderService.getOrderOrThrow(anyLong())).willReturn(order)
        given(order.finalPrice).willReturn(10000L) // 실제 주문은 만원

        given(paymentStrategyFactory.getStrategy(provider)).willReturn(paymentClientStrategy)
        // 결제 금액이 100원인 상황 모킹
        given(paymentClientStrategy.getPaymentInfo(anyString())).willReturn(
            CommonPaymentInfo(
                paymentId = paymentId,
                provider = provider,
                isPaid = true,
                paidAmount = 100L,
            ),
        )

        // When & Then
        assertThatThrownBy {
            orderFacade.payOrder(1L, paymentId, provider, 10L)
        }.isInstanceOf(CustomException::class.java)
            .hasFieldOrPropertyWithValue("errorCode.code", "400-26")
    }

    @Test
    @DisplayName("[시스템] 웹훅/리다이렉트 성공 - 외부 알림을 통해 결제가 완료된다")
    fun handleExternalPayment_success() {
        // Given
        val orderId = 1L
        val paymentId = "imp_webhook_123"
        val provider = PaymentProvider.PORTONE_V2
        val order = mock(Order::class.java)

        given(orderService.getOrderOrThrow(orderId)).willReturn(order)
        given(order.status).willReturn(OrderStatus.AWAITING_PAYMENT) // 대기 상태
        given(order.finalPrice).willReturn(10000L)

        given(paymentStrategyFactory.getStrategy(provider)).willReturn(paymentClientStrategy)
        given(paymentClientStrategy.getPaymentInfo(paymentId)).willReturn(
            CommonPaymentInfo(
                paymentId = paymentId,
                provider = provider,
                isPaid = true,
                paidAmount = 10000L,
            ),
        )

        // When
        orderFacade.handleExternalPaymentNotification(orderId, paymentId, provider)

        // Then
        verify(orderService).processPayment(order, paymentId) // 최종 결제 처리 확인
    }

    @Test
    @DisplayName("[시스템] 중복 처리 방지 - 이미 PAID 상태면 검증을 수행하지 않는다")
    fun handleExternalPayment_already_paid() {
        // Given
        val order = mock(Order::class.java)
        val provider = PaymentProvider.PORTONE_V2

        given(orderService.getOrderOrThrow(anyLong())).willReturn(order)
        given(order.status).willReturn(OrderStatus.PAID) // 이미 완료된 상태

        // When
        orderFacade.handleExternalPaymentNotification(1L, "payment_id", provider)

        // Then
        verify(paymentStrategyFactory, never()).getStrategy(any()) // 팩토리 호출 자체가 일어나지 않아야 함
    }
}
