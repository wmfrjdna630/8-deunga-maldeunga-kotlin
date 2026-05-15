package com.team8.backend.domain.order.controller;

import com.team8.backend.domain.order.dto.request.OrderAddressRequest;
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest;
import com.team8.backend.domain.order.dto.request.PaymentRequest;
import com.team8.backend.domain.order.dto.response.OrderResponse;
import com.team8.backend.domain.order.entity.OrderFilter;
import com.team8.backend.domain.order.entity.OrderHistoryRole;
import com.team8.backend.domain.order.facade.OrderFacade;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.global.response.ApiResponse;
import com.team8.backend.global.response.PageResponse;
import com.team8.backend.global.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderFacade orderFacade;

    // [참여자] 주문 상세 조회 /api/orders/{orderId}
    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/{orderId}")
    public ApiResponse<OrderResponse> getOrder(
            @PathVariable Long orderId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(orderFacade.getOrder(orderId, userDetails.getUserId()));
    }

    // [구매자] 배송 정보 입력 /api/orders/{orderId}/shipping
    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/{orderId}/shipping")
    public ApiResponse<Void> updateAddress(
            @PathVariable Long orderId,
            @Valid @RequestBody OrderAddressRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        orderFacade.updateAddress(orderId, request, userDetails.getUserId());
        return ApiResponse.success(null);
    }

    // [구매자] 결제 /api/orders/{orderId}/pay
    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/{orderId}/pay")
    public ApiResponse<Void> payOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        orderFacade.payOrder(orderId, request.paymentId(), userDetails.getUserId());
        return ApiResponse.success(null);
    }

    // [판매자] 송장 번호 등록 /api/orders/{orderId}/tracking
    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/{orderId}/tracking")
    public ApiResponse<Void> registerTracking(
            @PathVariable Long orderId,
            @Valid @RequestBody OrderTrackingRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        orderFacade.registerTracking(orderId, request, userDetails.getUserId());
        return ApiResponse.success(null);
    }

    // [시스템] 모바일 리다이렉트 처리 (m_redirect_url 대응)
    @GetMapping("/payment/mobile-result")
    public void handleMobileRedirect(
            @RequestParam(value = "payment_id", required = false) String paymentId,
            @RequestParam("merchant_uid") String merchantUid,
            @RequestParam("imp_success") boolean success,
            HttpServletResponse response) throws IOException {

        // 1. 주문 ID 추출 (merchantUid 예: order_2_1714...)
        String[] parts = merchantUid.split("_");
        Long orderId = Long.parseLong(parts[1]);

        // 2. 결제 성공 시 로직 처리
        if (success && paymentId != null) {
            try {
                orderFacade.handleExternalPaymentNotification(orderId, paymentId);
                // [성공] 프론트엔드 성공 페이지로 이동
                response.sendRedirect("http://localhost:3000/orders/" + orderId + "/success");
                return;
            } catch (Exception e) {
                log.error("[Mobile-Redirect-Error] 처리 중 오류 발생: {}", e.getMessage());
            }
        }

        // [실패] 프론트엔드 실패 페이지로 이동
        log.warn("[Mobile-Redirect-Fail] 결제 실패 혹은 처리 중단 - Order: {}", orderId);
        response.sendRedirect("http://localhost:3000/orders/" + orderId + "/failure");
    }


    // [시스템] 포트원 V2 웹훅 처리 (상태 동기화 및 재시도 대응)
    @PostMapping("/webhook")
    public ApiResponse<Void> portoneWebhook(@RequestBody Map<String, Object> payload) {
        // 1. 페이로드 추출 (V2 paymentId 우선 확인)
        String paymentId = (String) payload.get("paymentId");
        if (paymentId == null) {
            paymentId = (String) payload.get("payment_id");
        }
        String merchantUid = (String) payload.get("merchant_uid");

        log.info("[PortOne-Webhook] 알림 수신 - paymentId: {}, merchantUid: {}", paymentId, merchantUid);

        // 2. 필수 데이터 검증
        if (paymentId == null || merchantUid == null) {
            return ApiResponse.success(null);
        }

        try {
            // 3. 비즈니스 로직 실행
            Long orderId = Long.parseLong(merchantUid.split("_")[1]);
            orderFacade.handleExternalPaymentNotification(orderId, paymentId);
            return ApiResponse.success(null);

        } catch (Exception e) {
            // 4. [재시도] 서버 에러 발생 시 예외를 던져 포트원 재시도 유도
            log.error("[PortOne-Webhook-Error] 처리 실패: {}", e.getMessage());
            throw new RuntimeException("Webhook retry requested");
        }
    }

    // [참여자] 내 거래 내역 조회 /api/orders/me
    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public ApiResponse<PageResponse<OrderResponse>> getMyOrders(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(required = false) OrderHistoryRole role,
            @RequestParam(required = false) OrderFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // page/size와 role/filter 조건을 Service에 넘겨 Repository 조회 조건으로 사용합니다.
        // Controller는 API 파라미터를 수집하고, 실제 BUYER/SELLER/status 조건 해석은 Service/Repository 계층에 위임합니다.
        Page<OrderResponse> myOrders = orderService.getMyOrders(userDetails.getUserId(), role, filter, page, size);
        return ApiResponse.success(PageResponse.from(myOrders));
    }
}
