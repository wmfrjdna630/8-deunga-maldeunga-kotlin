package com.team8.backend.domain.order.scheduler

import com.team8.backend.domain.order.repository.OrderRepository
import java.time.LocalDateTime
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

// 테스트 프로필(test) 제외하고 상시 구동 (Redis 큐 보조 안전망)
@Profile("!test")
@Component
class OrderScheduler(
    private val orderRepository: OrderRepository,
) {
    // 서버 기동 완료 시 즉시 만료된 주문 처리 (다운타임 중 누락 데이터 구출)
    @EventListener(ApplicationReadyEvent::class)
    fun onStartUp() {
        log.info("서버 기동 완료: 만료된 주문 타임아웃 처리 시작")
        this.handleOrderTimeouts()
    }

    // 작업 중첩 방지 및 DB 부하 최소화를 위해 5분 주기로 실행
    @Scheduled(fixedDelay = 300000, initialDelay = 300000)
    fun handleOrderTimeouts() {
        val now = LocalDateTime.now()

        // 1. 미결제 대상 벌크 처리 (AWAITING_PAYMENT -> NOT_PAID)
        val paymentCount =
            try {
                orderRepository.updatePaymentTimeouts(now)
            } catch (e: Exception) {
                log.error("[Order] 미결제 타임아웃 벌크 처리 중 오류 발생: ${e.message}")
                0
            }

        // 2. 미출고 대상 벌크 처리 (PAID -> NOT_DELIVERED)
        val deliveryCount =
            try {
                orderRepository.updateDeliveryTimeouts(now)
            } catch (e: Exception) {
                log.error("[Order] 미출고 타임아웃 벌크 처리 중 오류 발생: ${e.message}")
                0
            }

        // 변경된 건수가 있을 때만 로그 출력
        if (paymentCount > 0 || deliveryCount > 0) {
            log.info("[Order] 타임아웃 처리: 미결제 취소 ${paymentCount}건, 미출고 처리 ${deliveryCount}건 복구 완료")
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(OrderScheduler::class.java)
    }
}
