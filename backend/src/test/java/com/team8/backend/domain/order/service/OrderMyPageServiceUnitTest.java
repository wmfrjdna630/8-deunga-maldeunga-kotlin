package com.team8.backend.domain.order.service;

import com.team8.backend.domain.order.dto.response.OrderResponse;
import com.team8.backend.domain.order.entity.OrderFilter;
import com.team8.backend.domain.order.entity.OrderHistoryRole;
import com.team8.backend.domain.order.entity.OrderStatus;
import com.team8.backend.domain.order.repository.OrderRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderMyPageServiceUnitTest {

    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final OrderService orderService = new OrderService(orderRepository);

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    void page가_음수이면_예외가_발생한다() {
        Long userId = 1L;

        assertThatThrownBy(() -> orderService.getMyOrders(userId, null, null, -1, 10))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    void size가_0이면_예외가_발생한다() {
        Long userId = 1L;

        assertThatThrownBy(() -> orderService.getMyOrders(userId, null, null, 0, 0))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    void size가_최대값보다_크면_100으로_제한한다() {
        Long userId = 1L;
        Page<OrderResponse> emptyPage = new PageImpl<>(List.of());
        when(orderRepository.findMyOrdersByCondition(eq(userId), eq(OrderHistoryRole.BUYER), eq(null), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(emptyPage);

        orderService.getMyOrders(userId, OrderHistoryRole.BUYER, null, 0, 101);

        // Service가 클라이언트 요청 size를 최대 100으로 제한한 뒤 Repository 조건에 넘기는지 확인합니다.
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderRepository).findMyOrdersByCondition(eq(userId), eq(OrderHistoryRole.BUYER), eq(null), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
    }

    @Test
    @DisplayName("filter=ONGOING이면 진행 중 상태 집합을 Repository에 전달한다")
    void ongoing_filter이면_진행중_상태를_전달한다() {
        Long userId = 1L;
        when(orderRepository.findMyOrdersByCondition(eq(userId), eq(null), org.mockito.ArgumentMatchers.anyCollection(), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        orderService.getMyOrders(userId, null, OrderFilter.ONGOING, 0, 10);

        // ONGOING 필터가 Repository의 status in 조건으로 전달될 상태 집합으로 변환되는지 검증합니다.
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<OrderStatus>> statusesCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(orderRepository).findMyOrdersByCondition(eq(userId), eq(null), statusesCaptor.capture(), org.mockito.ArgumentMatchers.any(Pageable.class));
        assertThat(statusesCaptor.getValue())
                .containsExactlyInAnyOrder(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING);
    }

    @Test
    @DisplayName("Repository 조회 결과를 그대로 Page<OrderResponse> 형태로 반환한다")
    void repository_조회_결과를_page_response_형태로_반환한다() {
        Long userId = 1L;
        OrderResponse response = orderResponse(10L, userId, 2L, OrderStatus.PAID);
        Page<OrderResponse> page = new PageImpl<>(List.of(response));
        when(orderRepository.findMyOrdersByCondition(eq(userId), eq(OrderHistoryRole.BUYER), eq(null), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(page);

        Page<OrderResponse> result = orderService.getMyOrders(userId, OrderHistoryRole.BUYER, null, 0, 10);

        // Repository가 이미 OrderResponse Page를 만들기 때문에 Service는 응답 DTO 구조를 바꾸지 않고 그대로 반환합니다.
        assertThat(result.getContent()).containsExactly(response);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    private OrderResponse orderResponse(Long orderId, Long bidderId, Long sellerId, OrderStatus status) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);
        return new OrderResponse(
                orderId,
                100L + orderId,
                "테스트 경매",
                "/img.jpg",
                bidderId,
                sellerId,
                1_000L,
                status,
                "Seoul",
                null,
                now,
                null,
                now.plusHours(48),
                null,
                0L
        );
    }
}
