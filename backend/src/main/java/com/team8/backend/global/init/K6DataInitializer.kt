package com.team8.backend.global.init

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Component
@Profile("k6")
class K6DataInitializer(
    private val userRepository: UserRepository,
    private val auctionRepository: AuctionRepository,
    private val passwordEncoder: PasswordEncoder
) : ApplicationRunner {

    @Transactional
    override fun run(args: ApplicationArguments) {
        if (userRepository.count() > 0) {
            return  // 재시작 시 중복 시딩 방지 (ddl-auto: update 환경)
        }
        val encodedPw = passwordEncoder.encode("Test1234!")

        val seller = User.create("seller@k6.test", encodedPw!!, "K6Seller", "Seoul")
        userRepository.save(seller)

        for (i in 1..10) {
            userRepository.save(
                User.create("buyer" + i + "@k6.test", encodedPw, "Buyer" + i, "Seoul")
            )
        }

        val now = LocalDateTime.now()
        for (i in 1..20) {
            auctionRepository.save(
                Auction.builder()
                    .seller(seller)
                    .title("K6 Test Auction " + i)
                    .description("load test")
                    .startPrice(10000L)
                    .currentPrice(10000L)
                    .bidUnit(1000)
                    .status(AuctionStatus.ONGOING)
                    .startedAt(now.minusHours(1))
                    .endedAt(now.plusHours(48))
                    .build()
            )
        }
    }
}
