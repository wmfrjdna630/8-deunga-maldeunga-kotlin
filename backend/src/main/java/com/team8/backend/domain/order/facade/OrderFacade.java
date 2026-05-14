package com.team8.backend.domain.order.facade;

import com.team8.backend.domain.order.dto.request.OrderAddressRequest;
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest;
import com.team8.backend.domain.order.dto.response.OrderResponse;
import com.team8.backend.domain.order.entity.Order;
import com.team8.backend.domain.order.entity.OrderStatus;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.order.service.PortOneService;
import com.team8.backend.domain.order.validator.OrderAddressValidator;
import com.team8.backend.domain.order.validator.OrderPaymentValidator;
import com.team8.backend.domain.order.validator.OrderShippingValidator;
import com.team8.backend.domain.order.validator.authority.OrderParticipantAuthorityValidator;
import com.team8.backend.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderFacade {

    private final OrderService orderService;
    private final UserService userService;
    private final OrderAddressValidator orderAddressValidator;
    private final OrderPaymentValidator paymentValidator;
    private final OrderShippingValidator shippingValidator;
    private final OrderParticipantAuthorityValidator orderParticipantAuthorityValidator;
    private final PortOneService portOneService;


    // [참여자] 주문 상세 조회
    public OrderResponse getOrder(Long orderId, Long userId) {
        Order order = orderService.getOrderOrThrow(orderId);
        orderParticipantAuthorityValidator.validate(order, userId);
        return OrderResponse.from(order);
    }

    // [구매자] 배송 정보 입력
    @Transactional
    public void updateAddress(Long orderId, OrderAddressRequest request, Long userId) {
        // 낙관성 락을 적용한 조회 로직
        Order order = orderService.getOrderOrThrow(orderId);

        // [구매자] 배송지 수정 가능 여부
        orderAddressValidator.validate(order, userId);

        // [구매자] 배송지 수정 
        orderService.updateAddress(order, request.shippingAddress());

        // 주문 과정에서 기본 배송지로 저장 시 업데이트 
        if (request.saveAsDefault()) {
            userService.updateDefaultAddress(userId, request.shippingAddress());
        }
    }

    // [구매자] 결제 처리 (AWAITING_PAYMENT -> PAID) 
    @Transactional
    public void payOrder(Long orderId, String paymentId, Long userId) {
        log.info("[Payment-Start] PC 결제 요청 - orderId: {}, paymentId: {}, userId: {}", orderId, paymentId, userId);

        // 낙관성 락을 적용한 조회 로직
        Order order = orderService.getOrderOrThrow(orderId);

        // [구매자] 결제 가능 여부 및 권한 체크
        paymentValidator.validate(order, userId);

        // [공통] 포트원 결제 정보 검증 및 주문 처리
        validateAndProcessPayment(order, paymentId);
    }

    // [판매자] 송장 번호 등록 및 배송 시작  (PAID-> DELIVERING)
    @Transactional
    public void registerTracking(Long orderId, OrderTrackingRequest request, Long userId) {
        // 낙관성 락을 적용한 조회 로직
        Order order = orderService.getOrderOrThrow(orderId);

        // [판매자] 송장 등록 가능 여부 및 본인 확인 검증
        shippingValidator.validate(order, userId);

        // [판매자] 송장 번호 등록 및 배송 시작  (PAID-> DELIVERING)
        orderService.processShipping(order, request.trackingNumber());
    }

    // [시스템] 모바일 리다이렉트 및 웹훅 처리 (AWAITING_PAYMENT -> PAID)
    @Transactional
    public void handleExternalPaymentNotification(Long orderId, String paymentId) {
        log.info("[Payment-Start] 외부 결제 알림 수신 - Order: {}, PaymentId: {}", orderId, paymentId);

        // 낙관성 락을 적용한 조회 로직
        Order order = orderService.getOrderOrThrow(orderId);

        // 이미 결제 완료된 건은 즉시 종료 (중복 처리 방지)
        if (order.getStatus() == OrderStatus.PAID) {
            log.info("[Payment-Skip] 이미 결제 완료된 주문입니다. - Order: {}", orderId);
            return;
        }

        // [공통] 포트원 결제 정보 검증 및 주문 처리
        validateAndProcessPayment(order, paymentId);
    }

    // [공통] 포트원 결제 정보 검증 및 주문 처리
    private void validateAndProcessPayment(Order order, String paymentId) {
        log.info("[Payment-Validation] 결제 데이터 검증 시작 - Order: {}, PaymentId: {}", order.getOrderId(), paymentId);

        // 1. 포트원 API 연동을 위한 액세스 토큰 발급 (V2)
        String accessToken = portOneService.getAccessToken();

        // 2. 결제 고유 번호(paymentId)로 외부 결제 정보 조회
        java.util.Map<String, Object> paymentData = portOneService.getPaymentInfo(paymentId, accessToken);
        if (paymentData == null) {
            throw new com.team8.backend.global.exception.CustomException(com.team8.backend.global.exception.ErrorCode.PORTONE_ERROR);
        }

        // 3. 트랜잭션 목록 중 실제 결제 주체(is_primary) 데이터 추출
        @SuppressWarnings("unchecked")
        java.util.List<java.util.Map<String, Object>> transactions =
                (java.util.List<java.util.Map<String, Object>>) paymentData.get("transactions");

        java.util.Map<String, Object> primaryTx = null;
        if (transactions != null) {
            primaryTx = transactions.stream()
                    .filter(tx -> Boolean.TRUE.equals(tx.get("is_primary")))
                    .findFirst()
                    .orElse(null);
        }

        if (primaryTx == null) {
            log.error("[Payment-Fail] 대표 결제 정보를 찾을 수 없습니다.");
            throw new com.team8.backend.global.exception.CustomException(com.team8.backend.global.exception.ErrorCode.PORTONE_ERROR);
        }

        // 4. 결제 상태 및 최종 결제 금액 데이터 추출
        String status = (String) primaryTx.get("status");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> amountMap = (java.util.Map<String, Object>) primaryTx.get("amount");

        // 실결제 총액 추출 (데이터 누락 대비 Null 체크 및 안전한 형변환)
        long paidAmount = 0L;
        if (amountMap != null && amountMap.get("total") != null) {
            paidAmount = ((Number) amountMap.get("total")).longValue();
        }

        // 5. 외부 결제 결과 데이터 검증
        // 포트원 실결제 상태가 완료(PAID)된 경우만 처리 가능
        if (!"PAID".equals(status)) {
            log.warn("[Payment-Fail] 결제가 완료되지 않은 상태입니다: {}", status);
            throw new com.team8.backend.global.exception.CustomException(com.team8.backend.global.exception.ErrorCode.INVALID_ORDER_STATE); // 400-6
        }

        // 결제 금액 불일치 (위변조 확인)
        if (order.getFinalPrice() != paidAmount) {
            log.warn("[Payment-Fail] 결제 금액 불일치 - DB: {}, PortOne: {}", order.getFinalPrice(), paidAmount);
            throw new com.team8.backend.global.exception.CustomException(com.team8.backend.global.exception.ErrorCode.PAYMENT_AMOUNT_MISMATCH); // 400-45
        }

        // 6. [구매자] 결제 처리 (AWAITING_PAYMENT -> PAID) 
        orderService.processPayment(order, paymentId);
        log.info("[Payment-Success] 검증 및 상태 업데이트 완료 - Order: {}", order.getOrderId());
    }
}
