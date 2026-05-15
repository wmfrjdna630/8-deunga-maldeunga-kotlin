package com.team8.backend.domain.order.service;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.order.dto.response.OrderResponse;
import com.team8.backend.domain.order.entity.Order;
import com.team8.backend.domain.order.entity.OrderFilter;
import com.team8.backend.domain.order.entity.OrderHistoryRole;
import com.team8.backend.domain.order.entity.OrderStatus;
import com.team8.backend.domain.order.repository.OrderRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository orderRepository;

    private static final Set<OrderStatus> ONGOING_STATUSES =
            EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING);
    private static final Set<OrderStatus> COMPLETED_STATUSES =
            EnumSet.of(OrderStatus.DELIVERED, OrderStatus.NOT_PAID, OrderStatus.NOT_DELIVERED);
    private static final int MAX_PAGE_SIZE = 100;

    // 경매 낙찰 시 주문 생성
    @Transactional
    public void createOrder(Auction auction, User bidder, Long finalPrice) {
        orderRepository.save(Order.builder()
                .auction(auction)
                .bidder(bidder)
                .seller(auction.getSeller())
                .finalPrice(finalPrice)
                .shippingAddress(bidder.getAddress())
                .createdAt(LocalDateTime.now())
                .build());
    }

    // 공통 조회 로직
    public Order getOrderOrThrow(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.ORDER_NOT_FOUND));
    }

    // [구매자] 배송지 수정
    @Transactional
    public void updateAddress(Order order, String newAddress) {
        order.updateShippingAddress(newAddress);
    }

    // [구매자] 결제 처리 (AWAITING_PAYMENT -> PAID)
    @Transactional
    public void processPayment(Order order, String paymentId) {
        order.pay(LocalDateTime.now(), paymentId);
    }

    // [판매자] 송장 번호 등록 및 배송 시작 (PAID-> DELIVERING)
    @Transactional
    public void processShipping(Order order, String trackingNumber) {
        order.startDelivery(trackingNumber);
    }

    // [참여자] 내 거래 내역 조회
    public Page<OrderResponse> getMyOrders(Long userId, OrderHistoryRole role, OrderFilter filter, int page, int size) {
        validatePageRequest(page, size);

        // page/size 기반으로 필요한 구간만 조회하고, 최대 size는 서비스에서 제한합니다.
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE));
        Set<OrderStatus> statuses = getStatuses(filter);

        // role과 filter/status 조건은 Repository에서 Querydsl 조건으로 조합합니다.
        return orderRepository.findMyOrdersByCondition(userId, role, statuses, pageRequest);
    }

    private void validatePageRequest(int page, int size) {
        if (page < 0 || size < 1) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private Set<OrderStatus> getStatuses(OrderFilter filter) {
        if (filter == null) {
            // 필터가 없으면 status 조건을 붙이지 않고 역할 조건만으로 전체 거래 이력을 조회합니다.
            return null;
        }

        return switch (filter) {
            case ONGOING -> ONGOING_STATUSES;
            case COMPLETED -> COMPLETED_STATUSES;
        };
    }
}
