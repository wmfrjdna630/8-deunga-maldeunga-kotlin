package com.team8.backend.domain.order.controller

import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest
import com.team8.backend.domain.order.dto.request.PaymentRequest
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.response.PageResponse
import com.team8.backend.global.security.CustomUserDetails
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.io.IOException

@RestController
@RequestMapping("/api/orders")
class OrderController(
    private val orderService: OrderService,
    private val orderFacade: OrderFacade,
) {
    companion object {
        private val log = LoggerFactory.getLogger(OrderController::class.java)
    }

    // [참여자] 주문 상세 조회 /api/orders/{orderId}
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/{orderId}")
    fun getOrder(
        @PathVariable orderId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ApiResponse<OrderResponse> = ApiResponse.success(orderFacade.getOrder(orderId, userDetails.userId))

    // [구매자] 배송 정보 입력 /api/orders/{orderId}/shipping
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/{orderId}/shipping")
    fun updateAddress(
        @PathVariable orderId: Long,
        @RequestBody @Valid request: OrderAddressRequest,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ApiResponse<Unit> {
        orderFacade.updateAddress(orderId, request, userDetails.userId)
        return ApiResponse.success(Unit)
    }

    // [구매자] 결제 /api/orders/{orderId}/pay
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/{orderId}/pay")
    fun payOrder(
        @PathVariable orderId: Long,
        @RequestBody @Valid request: PaymentRequest,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ApiResponse<Unit> {
        orderFacade.payOrder(
            orderId,
            request.paymentId,
            PaymentProvider.PORTONE_V2,
            userDetails.userId,
        )
        return ApiResponse.success(Unit)
    }

    // [판매자] 송장 번호 등록 /api/orders/{orderId}/tracking
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/{orderId}/tracking")
    fun registerTracking(
        @PathVariable orderId: Long,
        @RequestBody @Valid request: OrderTrackingRequest,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ApiResponse<Unit> {
        orderFacade.registerTracking(orderId, request, userDetails.userId)
        return ApiResponse.success(Unit)
    }

    // [시스템] 모바일 리다이렉트 처리 (m_redirect_url 대응)
    @GetMapping("/payment/mobile-result")
    @Throws(IOException::class)
    fun handleMobileRedirect(
        @RequestParam(value = "payment_id", required = false) paymentId: String?,
        @RequestParam("merchant_uid") merchantUid: String,
        @RequestParam("imp_success") success: Boolean,
        response: HttpServletResponse,
    ) {
        // 주문 ID 추출 (merchantUid 예: order_2_1714...)
        val orderId =
            runCatching { merchantUid.split("_")[1].toLong() }.getOrNull()
                ?: throw CustomException(ErrorCode.INVALID_REQUEST)

        // 결제 성공 시 로직 처리
        if (success && paymentId != null) {
            try {
                orderFacade.handleExternalPaymentNotification(
                    orderId,
                    paymentId,
                    PaymentProvider.PORTONE_V2,
                )
                // [성공] 프론트엔드 성공 페이지로 이동
                response.sendRedirect("http://localhost:3000/orders/$orderId/success")
                return
            } catch (e: Exception) {
                log.error("[Mobile-Redirect-Error] 처리 중 오류 발생: ${e.message}")
            }
        }

        // [실패] 프론트엔드 실패 페이지로 이동
        log.warn("[Mobile-Redirect-Fail] 결제 실패 혹은 처리 중단 - Order: $orderId")
        response.sendRedirect("http://localhost:3000/orders/$orderId/failure")
    }

    // [시스템] 포트원 V2 웹훅 처리 (상태 동기화 및 재시도 대응)
    @PostMapping("/webhook")
    fun portoneWebhook(
        @RequestBody payload: Map<String, Any>,
    ): ApiResponse<Unit> {
        // 페이로드 추출 (V2 paymentId 우선 확인)
        val paymentId = (payload["paymentId"] ?: payload["payment_id"]) as? String
        val merchantUid = payload["merchant_uid"] as? String

        log.info("[PortOne-Webhook] 알림 수신 - paymentId: $paymentId, merchantUid: $merchantUid")

        // 필수 데이터 검증
        if (paymentId == null || merchantUid == null) {
            return ApiResponse.success(Unit)
        }

        return try {
            // 비즈니스 로직 실행
            val orderId =
                runCatching { merchantUid.split("_")[1].toLong() }.getOrNull()
                    ?: throw CustomException(ErrorCode.INVALID_REQUEST)

            orderFacade.handleExternalPaymentNotification(
                orderId,
                paymentId,
                PaymentProvider.PORTONE_V2,
            )
            ApiResponse.success(Unit)
        } catch (e: Exception) {
            // [재시도] 서버 에러 발생 시 예외를 던져 포트원 재시도 유도
            log.error("[PortOne-Webhook-Error] 처리 실패: ${e.message}")
            throw RuntimeException("Webhook retry requested")
        }
    }

    // [참여자] 내 거래 내역 조회 /api/orders/me
    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me")
    fun getMyOrders(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @RequestParam(required = false) role: OrderHistoryRole?,
        @RequestParam(required = false) filter: OrderFilter?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int,
    ): ApiResponse<PageResponse<OrderResponse>> {
        val myOrders: Page<OrderResponse> =
            orderService.getMyOrders(userDetails.userId, role, filter, page, size)

        return ApiResponse.success(PageResponse.from(myOrders))
    }
}
