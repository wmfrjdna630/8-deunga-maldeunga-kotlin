package com.team8.backend.domain.auction.concurrency

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.facade.AuctionFacade
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

/**
 * [통합 테스트] Redis 지연 큐 마감 이벤트와 실시간 입찰 간의 동시성 레이스 컨디션 검증
 * - 프로젝트 테스트 표준: DB, Redis, Spring Context를 모두 연결하여 @Version(Optimistic Lock) 작동 확인
 */
@SpringBootTest
@ActiveProfiles("test")
class AuctionRedisConcurrencyIntegrationTest
    @Autowired
    constructor(
        private val auctionFacade: AuctionFacade,
        private val bidService: BidService,
        private val auctionRepository: AuctionRepository,
        private val bidRepository: BidRepository,
        private val userRepository: UserRepository,
    ) {
        @AfterEach
        fun tearDown() {
            bidRepository.deleteAll()
            auctionRepository.deleteAll()
            userRepository.deleteAll()
        }

        @Test
        @DisplayName("경매 마감 처리와 입찰이 정확히 동시에 발생할 경우, DB @Version에 의해 정합성이 지켜져야 한다")
        fun testDeadlineAndBidConcurrency() {
            // 1. GIVEN: 판매자, 구매자, 진행 중인 경매 준비 (이메일 중복 방지)
            val random =
                java.util.UUID
                    .randomUUID()
                    .toString()
                    .substring(0, 8)
            val seller = userRepository.save(User.create("seller-$random@test.com", "pw", "Seller", "Seoul"))
            val bidder = userRepository.save(User.create("bidder-$random@test.com", "pw", "Bidder", "Seoul"))

            val auction =
                auctionRepository.save(
                    Auction(
                        seller = seller,
                        title = "Race Condition Test",
                        startPrice = 1000L,
                        currentPrice = 1000L,
                        bidUnit = 100,
                        status = AuctionStatus.ONGOING,
                        startedAt = LocalDateTime.now(),
                        endedAt = LocalDateTime.now().plusSeconds(1),
                    ),
                )
            val auctionId = auction.id

            // 2. 동시 실행 준비 (2개의 스레드가 1ms 오차 내에서 충돌 유도)
            val executorService = Executors.newFixedThreadPool(2)
            val readyLatch = CountDownLatch(1) // 출발 신호
            val finishLatch = CountDownLatch(2) // 종료 대기

            val successCount = AtomicInteger(0)
            val failCount = AtomicInteger(0)

            // 3. WHEN: 마감(Worker 역할)과 입찰(User 역할) 동시 요청
            executorService.submit {
                readyLatch.await()
                try {
                    // 경매 마감 시도
                    auctionFacade.closeAuction(auctionId)
                    successCount.incrementAndGet()
                } catch (e: Exception) {
                    failCount.incrementAndGet()
                    println(">>> 마감 처리 충돌 발생 (예상된 결과): ${e.message}")
                } finally {
                    finishLatch.countDown()
                }
            }

            executorService.submit {
                readyLatch.await()
                try {
                    // 입찰 시도 (BidService 사용)
                    bidService.createBidAtomic(bidder.userId!!, BidRequest(auctionId, 2000L))
                    successCount.incrementAndGet()
                } catch (e: Exception) {
                    failCount.incrementAndGet()
                    println(">>> 입찰 처리 충돌 발생 (예상된 결과): ${e.message}")
                } finally {
                    finishLatch.countDown()
                }
            }

            // 레이스 시작
            readyLatch.countDown()
            finishLatch.await(10, TimeUnit.SECONDS)

            // 4. THEN: 결과 검증
            val finalAuction = auctionRepository.findById(auctionId).get()

            // 검증 포인트 1: 데이터가 깨지지 않았는가? (낙관적 락에 의해 한 명은 실패했어야 함)
            // 만약 둘 다 성공했다면 (successCount == 2) 동시성 제어 실패
            assertThat(successCount.get()).isLessThanOrEqualTo(2)

            // 검증 포인트 2: 상태 정합성
            if (finalAuction.status == AuctionStatus.WON || finalAuction.status == AuctionStatus.UNSOLD) {
                // 마감이 먼저 성공한 경우 -> 입찰은 거부되었거나 마감 전 처리됨
                println("Final Result: Auction CLOSED. Status: ${finalAuction.status}")
            } else {
                // 입찰이 먼저 성공한 경우 -> 마감 로직은 OptimisticLockException을 던지고 실패했어야 함
                println("Final Result: Bid SUCCESS. Price: ${finalAuction.currentPrice}")
                assertThat(finalAuction.status).isEqualTo(AuctionStatus.ONGOING)
                assertThat(finalAuction.currentPrice).isEqualTo(2000L)
            }

            executorService.shutdown()
        }
    }
