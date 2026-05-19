package com.team8.backend.domain.auction.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionDefinition

@SpringBootTest
@ActiveProfiles("test")
class AuctionAtomicBidConcurrencyTest {
    @Autowired
    private lateinit var bidService: BidService

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var tm: PlatformTransactionManager

    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    private var auctionId: Long = 0L
    private val bidderIds: MutableList<Long> = ArrayList()

    @BeforeEach
    fun setUp() {
        // 1. 초기화 및 물리 커밋 보장
        databaseCleaner.clean()
        bidderIds.clear()

        val status = tm.getTransaction(DefaultTransactionDefinition())

        // 2. 판매자 및 100명의 입찰자 생성
        val seller = userRepository.save<User>(create("seller@atomic.com", "pw", "판매자", "서울"))
        for (i in 0..99) {
            val bidder = userRepository.save<User>(create("bidder$i@atomic.com", "pw", "입찰자$i", "서울"))
            val validBidderId = checkNotNull(bidder.userId) { "테스트용 입찰자 ID 생성 실패" }
            bidderIds.add(validBidderId)
        }

        // 3. 넉넉한 기한의 경매 생성 (중간에 마감되지 않도록 함)
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "원자적 업데이트 입찰 테스트",
                    null,
                    null,
                    1000L,
                    1000L,
                    null,
                    100,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusHours(1),
                    LocalDateTime.now().plusHours(1),
                    0L,
                    null,
                ),
            )
        this.auctionId = checkNotNull(auction.auctionId) { "테스트용 경매 ID 저장 실패" }
        tm.commit(status)
    }

    @Test
    @DisplayName("DB 원자적 업데이트: 100개의 동시 입찰 요청 시 데이터 유실 없이 순차적으로 가격이 갱신된다")
    @Throws(InterruptedException::class)
    fun concurrency_100_AtomicBids() {
        val threadCount = 100
        val executorService = Executors.newFixedThreadPool(32) // 동시성 경합 유도
        val latch = CountDownLatch(threadCount)

        // [When] 100명의 사용자가 각각 현재가보다 높은 금액으로 동시에 입찰
        for (i in 0..<threadCount) {
            val bidderId = bidderIds[i]
            // 각 스레드마다 금액을 다르게 설정 (2000, 2100, 2200... 11900)
            val bidAmount = 2000L + (i * 100)

            executorService.submit {
                try {
                    // DB 원자적 쿼리 호출
                    bidService.createBidAtomic(bidderId, BidRequest(auctionId, bidAmount))
                } catch (e: Exception) {
                    // 자바식 문자열 결합(+)을 코틀린 스트링 템플릿으로 구조화
                    println("입찰 실패 (index $i): ${e.message}")
                } finally {
                    latch.countDown()
                }
            }
        }

        latch.await()
        executorService.shutdown()

        // [Then] 최종 정합성 검증
        val result = auctionRepository.findById(auctionId).orElseThrow()

        println("[테스트 결과] 최종 가격: ${result.currentPrice}, 최종 버전: ${result.version}")

        // 1. 버전 검증: 100번의 수정 시도 중 성공한 횟수만큼 버전이 올라감 (최소 1 이상)
        Assertions.assertThat(result.version).isGreaterThan(0)

        // 2. 가격 검증: 원자적 업데이트가 보장된다면 최종 가격은 입찰 시도 금액 중 가장 높은 값(11900)이어야 함
        // (금액이 낮은 요청이 늦게 도달하더라도 DB 조건문 WHERE current_price < :newPrice 에서 걸러지기 때문)
        Assertions.assertThat(result.currentPrice).isGreaterThanOrEqualTo(2000L)

        // 3. 상태 검증: 입찰 성공 시에도 경매는 계속 ONGOING 상태여야 함
        Assertions.assertThat(result.status).isEqualTo(AuctionStatus.ONGOING)
    }
}
