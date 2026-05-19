package com.team8.backend.domain.auction.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import jakarta.persistence.EntityManager
import java.time.LocalDateTime
import org.assertj.core.api.AssertionsForClassTypes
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
internal class AuctionSchedulerIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var auctionScheduler: AuctionScheduler

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var tm: PlatformTransactionManager

    @Autowired
    private lateinit var em: EntityManager

    @BeforeEach
    fun setUp() {
        em.clear()

        val status = tm.getTransaction(DefaultTransactionDefinition())
        databaseCleaner.clean()
        tm.commit(status)
    }

    @Test
    @DisplayName("경매가 100개 이상일 때 Slice(청크 처리) 루프를 통해 모두 정상 마감된다")
    fun processExpiredAuctions_ChunkTest() {
        // [Given] 120개의 만료된 경매 생성
        val status = tm.getTransaction(DefaultTransactionDefinition())
        val seller = userRepository.save<User>(create("s@t.com", "p", "S", "A"))

        val auctions =
            List(120) { i ->
                Auction(
                    null,
                    seller,
                    "T$i",
                    null,
                    null,
                    100L,
                    100L,
                    null,
                    10,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().minusMinutes(1),
                    0L,
                    null,
                )
            }

        // 💡 개별 save() 대신 saveAll() 사용 (속도 대폭 개선)
        auctionRepository.saveAll(auctions)
        tm.commit(status)

        // [When] 스케줄러 실행
        auctionScheduler.processExpiredAuctions()

        // [Then]
        // 💡 조회 전 영속성 컨텍스트를 비워 DB의 최신 상태를 직접 확인
        em.clear()

        // 💡 복잡한 자바 스트림 대신 코틀린 내장 확장 함수 count { ... } 활용
        val ongoingCount =
            auctionRepository.findAll().count {
                it.status == AuctionStatus.ONGOING
            }

        AssertionsForClassTypes.assertThat(ongoingCount).isEqualTo(0)
    }
}
