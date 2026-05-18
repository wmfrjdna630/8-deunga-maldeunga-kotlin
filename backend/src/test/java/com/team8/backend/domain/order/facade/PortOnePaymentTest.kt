package com.team8.backend.domain.order.facade

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.order.validator.OrderAddressValidator
import com.team8.backend.domain.order.validator.OrderPaymentValidator
import com.team8.backend.domain.order.validator.OrderShippingValidator
import com.team8.backend.domain.order.validator.authority.OrderParticipantAuthorityValidator
import com.team8.backend.domain.user.service.UserService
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
import org.mockito.kotlin.verify

@ExtendWith(MockitoExtension::class)
internal class PortOnePaymentTest {
    @Mock
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var portOneService: PortOneService

    @Mock
    private lateinit var paymentValidator: OrderPaymentValidator

    private lateinit var orderFacade: OrderFacade

    @BeforeEach
    fun setUp() {
        orderFacade =
            OrderFacade(
                orderService,
                mock(UserService::class.java),
                mock(OrderAddressValidator::class.java),
                paymentValidator,
                mock(OrderShippingValidator::class.java),
                mock(OrderParticipantAuthorityValidator::class.java),
                portOneService,
            )
    }

    @Test
    @DisplayName("결제 검증 성공 - 포트원 정보와 주문 정보가 일치하면 결제가 완료된다")
    fun payOrder_success() {
        // Given
        val orderId = 1L
        val userId = 10L
        val paymentId = "imp_valid"
        val order = mock(Order::class.java)

        given(orderService.getOrderOrThrow(orderId)).willReturn(order)
        given(order.finalPrice).willReturn(10000L)
        given(portOneService.accessToken).willReturn("token")
        given(portOneService.getPaymentInfo(paymentId, "token"))
            .willReturn(
                mapOf(
                    "transactions" to
                        listOf(
                            mapOf(
                                "is_primary" to true,
                                "status" to "PAID",
                                "amount" to mapOf("total" to 10000),
                            ),
                        ),
                ),
            )

        // When
        orderFacade.payOrder(orderId, paymentId, userId)

        // Then
        verify(orderService).processPayment(order, paymentId)
    }

    @Test
    @DisplayName("결제 검증 실패 - 결제 금액이 다르면 400-26 에러가 발생한다")
    fun payOrder_mismatch() {
        // Given
        val order = mock(Order::class.java)
        given(orderService.getOrderOrThrow(anyLong())).willReturn(order)
        given(order.finalPrice).willReturn(10000L) // 실제 주문은 만원
        given(portOneService.accessToken).willReturn("token")
        given(portOneService.getPaymentInfo(anyString(), anyString()))
            .willReturn(
                mapOf(
                    "transactions" to
                        listOf(
                            mapOf(
                                "is_primary" to true,
                                "status" to "PAID",
                                "amount" to mapOf("total" to 100),
                            ),
                        ),
                ),
            )

        // When & Then
        assertThatThrownBy {
            orderFacade.payOrder(1L, "payment_id", 10L)
        }.isInstanceOf(CustomException::class.java)
            .hasFieldOrPropertyWithValue("errorCode.code", "400-26")
    }

    @Test
    @DisplayName("[시스템] 웹훅/리다이렉트 성공 - 외부 알림을 통해 결제가 완료된다")
    fun handleExternalPayment_success() {
        // Given
        val orderId = 1L
        val paymentId = "imp_webhook_123"
        val order = mock(Order::class.java)

        given(orderService.getOrderOrThrow(orderId)).willReturn(order)
        given(order.status).willReturn(OrderStatus.AWAITING_PAYMENT) // 대기 상태
        given(order.finalPrice).willReturn(10000L)

        given(portOneService.accessToken).willReturn("token")
        given(portOneService.getPaymentInfo(paymentId, "token"))
            .willReturn(
                mapOf(
                    "transactions" to
                        listOf(
                            mapOf(
                                "is_primary" to true,
                                "status" to "PAID",
                                "amount" to mapOf("total" to 10000),
                            ),
                        ),
                ),
            )

        // When
        orderFacade.handleExternalPaymentNotification(orderId, paymentId)

        // Then
        verify(orderService).processPayment(order, paymentId) // 최종 결제 처리 확인
    }

    @Test
    @DisplayName("[시스템] 중복 처리 방지 - 이미 PAID 상태면 검증을 수행하지 않는다")
    fun handleExternalPayment_already_paid() {
        // Given
        val order = mock(Order::class.java)
        given(orderService.getOrderOrThrow(anyLong())).willReturn(order)
        given(order.status).willReturn(OrderStatus.PAID) // 이미 완료된 상태

        // When
        orderFacade.handleExternalPaymentNotification(1L, "payment_id")

        // Then
        verify(portOneService, never()).accessToken // 포트원 API를 호출하지 않아야 함
    }
}
