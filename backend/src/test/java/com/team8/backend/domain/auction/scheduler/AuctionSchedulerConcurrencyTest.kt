package com.team8.backend.domain.auction.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.facade.AuctionFacade
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.assertj.core.api.AssertionsForClassTypes
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.DefaultTransactionDefinition

@Transactional
@SpringBootTest
@ActiveProfiles("test")
internal class AuctionSchedulerConcurrencyTest {
    @Autowired
    private lateinit var auctionFacade: AuctionFacade

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var bidRepository: BidRepository

    @Autowired
    private lateinit var tm: PlatformTransactionManager

    @Autowired
    private lateinit var bidService: BidService

    private var auctionId: Long = 0L
    private var bidderId: Long = 0L

    @BeforeEach
    fun setUp() {
        clearDatabase()

        val status = tm.getTransaction(DefaultTransactionDefinition())
        val seller = userRepository.save<User>(create("s@c.com", "p", "S", "서울"))
        val bidder = userRepository.save<User>(create("b@c.com", "p", "B", "서울"))

        // 마감 직전 상태의 경매 생성
        val a =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "동시성 경합 경매",
                    null,
                    null,
                    100L,
                    100L,
                    null,
                    10,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusSeconds(1),
                    0L,
                    null,
                ),
            )

        this.auctionId = checkNotNull(a.auctionId) { "테스트용 경매 ID 저장 실패" }
        this.bidderId = checkNotNull(bidder.userId) { "테스트용 입찰자 ID 저장 실패" }
        tm.commit(status)
    }

    @Test
    @DisplayName("원자적 입찰 업데이트와 낙관적 락 마감 처리가 동시에 발생해도 데이터 정합성이 유지된다")
    @Throws(InterruptedException::class)
    fun concurrency_AtomicBid_Vs_OptimisticClose() {
        val executorService = Executors.newFixedThreadPool(2)
        val latch = CountDownLatch(2)

        // 스레드 1: 스케줄러 마감 시도 (JPA 낙관적 락 기반)
        executorService.submit {
            try {
                auctionFacade.closeAuction(auctionId)
            } catch (ignored: Exception) {
                // 입찰이 먼저 성공하여 버전이 올라가면 OptimisticLockingFailureException 발생
            } finally {
                latch.countDown()
            }
        }

        // 스레드 2: 사용자가 입찰 시도 (DB 원자적 업데이트 기반)
        executorService.submit {
            try {
                // 원자적 업데이트 로직이 담긴 서비스 호출
                bidService.createBid(bidderId, BidRequest(auctionId, 2000L))
            } catch (ignored: Exception) {
                // 마감이 먼저 성공하여 상태가 바뀌면 쿼리 조건 불일치로 실패
            } finally {
                latch.countDown()
            }
        }

        latch.await()

        val result = auctionRepository.findById(auctionId).get()

        // 정합성 검증:
        // 1. 입찰이 먼저면 -> ONGOING (시간 연장됨)
        // 2. 마감이 먼저면 -> WON 또는 UNSOLD
        // 결과가 섞이거나 에러로 인해 데이터가 깨지면 안 됨

        AssertionsForClassTypes
            .assertThat(result.status)
            .isIn(AuctionStatus.ONGOING, AuctionStatus.WON, AuctionStatus.UNSOLD)
    }

    private fun clearDatabase() {
        val status = tm.getTransaction(DefaultTransactionDefinition())
        bidRepository.deleteAllInBatch()
        auctionRepository.deleteAllInBatch()
        userRepository.deleteAllInBatch()
        tm.commit(status)
    }
}
