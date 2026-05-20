package com.team8.backend.domain.auction.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.facade.AuctionFacade
import com.team8.backend.domain.auction.repository.AuctionRepository
import java.time.LocalDateTime
import java.util.function.Consumer
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent // 추가: 구동 완료 이벤트
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Slice
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

// 테스트 프로필(test)에서는 x
@Profile("!test")
@Component
class AuctionScheduler(
    private val auctionRepository: AuctionRepository,
    private val auctionFacade: AuctionFacade,
) {
    // 서버 기동 완료 시 즉시 만료된 경매 처리 (다운타임 중 누락 데이터 구출)
    @EventListener(ApplicationReadyEvent::class)
    fun onStartUp() {
        log.info("서버 기동 완료: 만료된 경매 마감 처리 시작")
        this.processExpiredAuctions()
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 300000)
    fun processExpiredAuctions() {
        val now = LocalDateTime.now()
        val pageSize = 100 // 청크 단위
        var totalProcessed = 0 // 처리된 경매 수

        while (true) {
            // Slice를 사용하여 0페이지부터 데이터를 100개씩 가져옴 (대용량 데이터 처리 최적화)
            val expiredSlice: Slice<Auction> =
                auctionRepository.findByStatusAndEndedAtBeforeAndDeletedAtIsNull(
                    AuctionStatus.ONGOING,
                    now,
                    PageRequest.of(0, pageSize),
                )

            if (expiredSlice.isEmpty) break

            // 각 경매에 대해 재시도 로직을 포함한 개별 마감 처리 실행
            expiredSlice.getContent().forEach(
                Consumer
                    { auction: Auction ->
                        this.tryCloseAuction(auction)
                    },
            )

            // 처리된 건수 합산
            totalProcessed += expiredSlice.numberOfElements

            // 다음 페이지가 없으면 루프 종료
            if (!expiredSlice.hasNext()) break
        }

        // 처리된 건수가 있을 때만 로그 출력
        if (totalProcessed > 0) {
            log.info("경매 마감 스케줄러 작동: 총 ${totalProcessed}건 복구 마감 처리 완료")
        }
    }

    private fun tryCloseAuction(auction: Auction) {
        val maxRetries = 3
        for (i in 0..<maxRetries) {
            try {
                auctionFacade.closeAuction(auction.id)
                break // 성공 시 루프 탈출
            } catch (e: OptimisticLockingFailureException) {
                log.warn("낙관적 락 충돌 (재시도 ${i + 1}/$maxRetries): ${auction.id}")
                if (i == maxRetries - 1) {
                    log.error("경매 ${auction.id} 마감 최종 실패")
                } else {
                    backoff(i)
                }
            } catch (e: Exception) {
                log.error("경매 ${auction.id} 처리 중 예상치 못한 오류: ${e.message}")
                break
            }
        }
    }

    private fun backoff(retryIndex: Int) {
        try {
            // i가 0부터 시작하므로 (100ms, 200ms, 300ms...) 점진적 대기
            Thread.sleep(100L * (retryIndex + 1))
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AuctionScheduler::class.java)
    }
}
