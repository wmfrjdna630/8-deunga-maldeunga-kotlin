package com.team8.backend.global.config

import java.time.LocalDateTime
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * K6 성능 테스트를 위한 초기 데이터 적재 컴포넌트
 */
@Suppress("MagicNumber")
@Component
@Profile("k6-perf")
class K6PerformanceTestInitializer(
    private val jdbcTemplate: JdbcTemplate,
    private val passwordEncoder: PasswordEncoder,
) : ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        //  특정 테스트 유저 존재 여부로 체크하여 중복 실행 방지
        val testUserEmail = "buyer-perf1@k6.test"
        val userExists =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = ?",
                Long::class.java,
                testUserEmail,
            ) ?: 0L

        if (userExists > 0L) {
            println(">>> [K6-PERF] Test data already exists. Skipping initialization.")
            return
        }

        println(">>> [K6-PERF] Starting bulk data seeding for performance test...")

        // 1. 테스트 유저 10명 생성 (ROLE_USER)
        val encodedPassword = passwordEncoder.encode("Test1234!")
        val now = LocalDateTime.now()
        val userInsertSql = "INSERT INTO users (email, password, nickname, role, created_at) VALUES (?, ?, ?, ?, ?)"

        for (i in 1..10) {
            jdbcTemplate.update(
                userInsertSql,
                "buyer-perf$i@k6.test",
                encodedPassword,
                "K6-Tester-$i",
                "ROLE_USER",
                now,
            )
        }

        // 2. 가상 판매자 생성 (경매를 소유할 계정)
        jdbcTemplate.update(
            userInsertSql,
            "seller-perf@k6.test",
            encodedPassword,
            "K6-Seller",
            "ROLE_USER",
            now,
        )
        val sellerId =
            jdbcTemplate.queryForObject(
                "SELECT user_id FROM users WHERE email = 'seller-perf@k6.test'",
                Long::class.java,
            )

        // 3. 경매 100,000건 벌크 적재 (JdbcTemplate batchUpdate 사용)
        val totalAuctions = 100000
        val batchSize = 1000
        val auctionStartTime = now
        val auctionEndTime = now.plusSeconds(30) // 정확히 30초 후 일제 마감 시뮬레이션

        // 테이블 이름: auction (entity mapping 확인됨)
        val auctionInsertSql =
            """
            INSERT INTO auction (title, seller_id, start_price, current_price, bid_unit, status, started_at, ended_at, version)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()

        for (i in 0 until (totalAuctions / batchSize)) {
            val batchArgs = mutableListOf<Array<Any>>()
            for (j in 1..batchSize) {
                val index = i * batchSize + j
                batchArgs.add(
                    arrayOf(
                        "Perf-Auction-$index",
                        sellerId as Any,
                        1000L,
                        1000L,
                        100,
                        "ONGOING",
                        auctionStartTime,
                        auctionEndTime,
                        0L,
                    ),
                )
            }
            jdbcTemplate.batchUpdate(auctionInsertSql, batchArgs)
            println(">>> [K6-PERF] Inserted ${(i + 1) * batchSize} / $totalAuctions auctions...")
        }

        println(">>> [K6-PERF] Seeding completed successfully.")
    }
}
