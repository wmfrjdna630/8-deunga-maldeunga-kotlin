package com.team8.backend.domain.order.facade;

import com.team8.backend.domain.order.entity.Order;
import com.team8.backend.domain.order.entity.OrderStatus;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.order.service.PortOneService;
import com.team8.backend.domain.order.validator.OrderAddressValidator;
import com.team8.backend.domain.order.validator.OrderPaymentValidator;
import com.team8.backend.domain.order.validator.OrderShippingValidator;
import com.team8.backend.domain.order.validator.authority.OrderParticipantAuthorityValidator;
import com.team8.backend.domain.user.service.UserService;
import com.team8.backend.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PortOnePaymentTest {
    @Mock
    private OrderService orderService;
    @Mock
    private PortOneService portOneService;
    @Mock
    private OrderPaymentValidator paymentValidator;

    private OrderFacade orderFacade;

    @BeforeEach
    void setUp() {
        orderFacade = new OrderFacade(
                orderService,
                mock(UserService.class),
                mock(OrderAddressValidator.class),
                paymentValidator,
                mock(OrderShippingValidator.class),
                mock(OrderParticipantAuthorityValidator.class),
                portOneService
        );
    }

    @Test
    @DisplayName("결제 검증 성공 - 포트원 정보와 주문 정보가 일치하면 결제가 완료된다")
    void payOrder_success() {
        // Given
        Long orderId = 1L, userId = 10L;
        String paymentId = "imp_valid";
        Order order = mock(Order.class);

        given(orderService.getOrderOrThrow(orderId)).willReturn(order);
        given(order.getFinalPrice()).willReturn(10000L);
        given(portOneService.getAccessToken()).willReturn("token");
        given(portOneService.getPaymentInfo(paymentId, "token"))
                .willReturn(Map.of("transactions", java.util.List.of(
                        Map.of("is_primary", true, "status", "PAID", "amount", Map.of("total", 10000))
                )));

        // When
        orderFacade.payOrder(orderId, paymentId, userId);

        // Then
        verify(orderService).processPayment(order, paymentId);
    }

    @Test
    @DisplayName("결제 검증 실패 - 결제 금액이 다르면 400-26 에러가 발생한다")
    void payOrder_mismatch() {
        // Given
        Order order = mock(Order.class);
        given(orderService.getOrderOrThrow(anyLong())).willReturn(order);
        given(order.getFinalPrice()).willReturn(10000L); // 실제 주문은 만원
        given(portOneService.getAccessToken()).willReturn("token");
        given(portOneService.getPaymentInfo(anyString(), anyString()))
                .willReturn(Map.of("transactions", java.util.List.of(
                        Map.of("is_primary", true, "status", "PAID", "amount", Map.of("total", 100))
                )));

        // When & Then
        assertThatThrownBy(() -> orderFacade.payOrder(1L, "payment_id", 10L))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode.code", "400-26");
    }

    @Test
    @DisplayName("[시스템] 웹훅/리다이렉트 성공 - 외부 알림을 통해 결제가 완료된다")
    void handleExternalPayment_success() {
        // Given
        Long orderId = 1L;
        String paymentId = "imp_webhook_123";
        Order order = mock(Order.class);

        given(orderService.getOrderOrThrow(orderId)).willReturn(order);
        given(order.getStatus()).willReturn(OrderStatus.AWAITING_PAYMENT); // 대기 상태
        given(order.getFinalPrice()).willReturn(10000L);

        given(portOneService.getAccessToken()).willReturn("token");
        given(portOneService.getPaymentInfo(paymentId, "token"))
                .willReturn(Map.of("transactions", java.util.List.of(
                        Map.of("is_primary", true, "status", "PAID", "amount", Map.of("total", 10000))
                )));

        // When
        orderFacade.handleExternalPaymentNotification(orderId, paymentId);

        // Then
        verify(orderService).processPayment(order, paymentId); // 최종 결제 처리 확인
    }

    @Test
    @DisplayName("[시스템] 중복 처리 방지 - 이미 PAID 상태면 검증을 수행하지 않는다")
    void handleExternalPayment_already_paid() {
        // Given
        Order order = mock(Order.class);
        given(orderService.getOrderOrThrow(anyLong())).willReturn(order);
        given(order.getStatus()).willReturn(OrderStatus.PAID); // 이미 완료된 상태

        // When
        orderFacade.handleExternalPaymentNotification(1L, "payment_id");

        // Then
        verify(portOneService, never()).getAccessToken(); // 포트원 API를 호출하지 않아야 함
    }
}
