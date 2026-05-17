package com.team8.backend.domain.order.entity;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class OrderEntityTest {

    @Test
    @DisplayName("결제 시 상태가 PAID로 변경되고 72시간의 출고 기한이 설정된다")
    void pay_Success() {
        // 1. Given: Builder에 필수 파라미터(auction, bidder, seller, finalPrice)를 채워줍니다.
        Order order = Order.builder()
                .auction(mock(Auction.class))
                .bidder(mock(User.class))
                .seller(mock(User.class))
                .finalPrice(1000L)
                .createdAt(LocalDateTime.now())
                .build();

        LocalDateTime paidAt = LocalDateTime.now();
        String paymentId = "imp_123456789";

        // 2. When
        order.pay(paidAt, paymentId);

        // 3. Then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(paidAt);
        assertThat(order.getPaymentId()).isEqualTo(paymentId);
        assertThat(order.getDeliveryDeadline()).isEqualTo(paidAt.plusHours(72));
    }

    @Test
    @DisplayName("48시간 기한이 지난 후에만 markNotPaid가 상태를 변경한다")
    void markNotPaid_TimeCheck() {
        Order oldOrder = Order.builder()
                .auction(mock(Auction.class))
                .bidder(mock(User.class))
                .seller(mock(User.class))
                .finalPrice(1000L)
                .createdAt(LocalDateTime.now().minusHours(49))
                .build();
        oldOrder.markNotPaid();
        assertThat(oldOrder.getStatus()).isEqualTo(OrderStatus.NOT_PAID);

        Order newOrder = Order.builder()
                .auction(mock(Auction.class))
                .bidder(mock(User.class))
                .seller(mock(User.class))
                .finalPrice(1000L)
                .createdAt(LocalDateTime.now())
                .build();
        newOrder.markNotPaid();
        assertThat(newOrder.getStatus()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
    }
}
