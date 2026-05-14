package com.team8.backend.domain.order.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class OrderEntityTest {

    @Test
    @DisplayName("결제 시 상태가 PAID로 변경되고 72시간의 출고 기한이 설정된다")
    void pay_Success() {
        // 1. Given
        Order order = Order.builder().createdAt(LocalDateTime.now()).build();
        LocalDateTime paidAt = LocalDateTime.now();
        String paymentId = "imp_123456789"; // 테스트용 포트원 결제 번호 추가

        // 2. When: 수정된 시그니처에 맞춰 두 개의 인자(시간, 결제번호)를 전달합니다.
        order.pay(paidAt, paymentId);

        // 3. Then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(paidAt);
        assertThat(order.getPaymentId()).isEqualTo(paymentId); // 결제 번호가 잘 저장되었는지도 확인합니다.
        assertThat(order.getDeliveryDeadline()).isEqualTo(paidAt.plusHours(72));
    }

    @Test
    @DisplayName("48시간 기한이 지난 후에만 markNotPaid가 상태를 변경한다")
    void markNotPaid_TimeCheck() {
        Order oldOrder = Order.builder().createdAt(LocalDateTime.now().minusHours(49)).build();
        oldOrder.markNotPaid();
        assertThat(oldOrder.getStatus()).isEqualTo(OrderStatus.NOT_PAID);

        Order newOrder = Order.builder().createdAt(LocalDateTime.now()).build();
        newOrder.markNotPaid();
        assertThat(newOrder.getStatus()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
    }
}
