package com.team8.backend.global.init

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("k6")
class K6DataInitializer(
    private val userRepository: UserRepository,
    private val auctionRepository: AuctionRepository,
    private val passwordEncoder: PasswordEncoder,
) : ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        if (userRepository.count() > 0) {
            return // 재시작 시 중복 시딩 방지 (ddl-auto: update 환경)
        }
        val encodedPw = passwordEncoder.encode("Test1234!") ?: throw IllegalStateException("Password encoding failed")

        val seller = User.create("seller@k6.test", encodedPw, "K6Seller", "Seoul")
        userRepository.save(seller)

        for (i in 1..10) {
            userRepository.save(
                User.create("buyer$i@k6.test", encodedPw, "Buyer$i", "Seoul"),
            )
        }

        val now = LocalDateTime.now()
        for (i in 1..20) {
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "K6 Test Auction $i",
                    "/images/default.jpg",
                    "load test",
                    10000L,
                    10000L,
                    null,
                    1000,
                    AuctionStatus.ONGOING,
                    now.minusHours(1),
                    now.plusHours(48),
                    0L,
                    null,
                ),
            )
        }
    }
}
