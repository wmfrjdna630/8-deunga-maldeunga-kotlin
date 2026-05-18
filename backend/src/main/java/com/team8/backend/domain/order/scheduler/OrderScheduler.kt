package com.team8.backend.domain.order.scheduler

import com.team8.backend.domain.order.repository.OrderRepository
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Component
class OrderScheduler(
    private val orderRepository: OrderRepository,
) {
    // 작업 중첩 방지 (이전 작업이 완전히 종료된 시점부터 1초 뒤에 실행)
    @Scheduled(fixedDelay = 1000)
    @Transactional // 벌크 업데이트는 하나의 트랜잭션으로 묶어 실행
    fun handleOrderTimeouts() {
        val now = LocalDateTime.now()

        // 1. 미결제 대상 벌크 처리 (AWAITING_PAYMENT -> NOT_PAID)
        val paymentCount = orderRepository.updatePaymentTimeouts(now)

        // 2. 미출고 대상 벌크 처리 (PAID -> NOT_DELIVERED)
        val deliveryCount = orderRepository.updateDeliveryTimeouts(now)

        // 변경된 건수가 있을 때만 로그 출력
        if (paymentCount > 0 || deliveryCount > 0) {
            log.info("[Order] 타임아웃 처리: 미결제 취소 ${paymentCount}건, 미출고 처리 ${deliveryCount}건")
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(OrderScheduler::class.java)
    }
}
