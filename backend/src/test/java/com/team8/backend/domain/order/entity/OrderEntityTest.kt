package com.team8.backend.domain.order.entity

import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mockito.mock
import org.mockito.junit.jupiter.MockitoExtension

@ExtendWith(MockitoExtension::class)
internal class OrderEntityTest {
    @Test
    @DisplayName("결제 시 상태가 PAID로 변경되고 72시간의 출고 기한이 설정된다")
    fun pay_Success() {
        // 1. Given
        val order =
            Order(
                auction = mock(),
                bidder = mock(),
                seller = mock(),
                finalPrice = 10000L,
                createdAt = LocalDateTime.now(),
                shippingAddress = null,
            )
        val paidAt = LocalDateTime.now()
        val paymentId = "imp_123456789" // 테스트용 포트원 결제 번호 추가

        // 2. When: 수정된 시그니처에 맞춰 두 개의 인자(시간, 결제번호)를 전달합니다.
        order.pay(paidAt, paymentId)

        // 3. Then
        assertThat(order.status).isEqualTo(OrderStatus.PAID)
        assertThat(order.paidAt).isEqualTo(paidAt)
        assertThat(order.paymentId).isEqualTo(paymentId) // 결제 번호가 잘 저장되었는지도 확인합니다.
        assertThat(order.deliveryDeadline).isEqualTo(paidAt.plusHours(72))
    }

    @Test
    @DisplayName("48시간 기한이 지난 후에만 markNotPaid가 상태를 변경한다")
    fun markNotPaid_TimeCheck() {
        val oldOrder =
            Order(
                auction = mock(),
                bidder = mock(),
                seller = mock(),
                finalPrice = 10000L,
                createdAt = LocalDateTime.now().minusHours(49),
                shippingAddress = null,
            )
        oldOrder.markNotPaid()
        assertThat(oldOrder.status).isEqualTo(OrderStatus.NOT_PAID)

        val newOrder =
            Order(
                auction = mock(),
                bidder = mock(),
                seller = mock(),
                finalPrice = 10000L,
                createdAt = LocalDateTime.now(),
                shippingAddress = null,
            )
        newOrder.markNotPaid()
        assertThat(newOrder.status).isEqualTo(OrderStatus.AWAITING_PAYMENT)
    }
}
