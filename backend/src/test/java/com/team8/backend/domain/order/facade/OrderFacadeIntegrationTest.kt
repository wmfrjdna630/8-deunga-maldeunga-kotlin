package com.team8.backend.domain.order.facade

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderFacadeIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var orderFacade: OrderFacade

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    private var orderId: Long = 0L
    private var unauthorizedUserId: Long = 0L

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        val seller = userRepository.save(User.create("s_f@t.com", "p", "S", "A"))
        val buyer = userRepository.save(User.create("b_f@t.com", "p", "B", "A"))
        val other = userRepository.save(User.create("o_f@t.com", "p", "O", "A"))

        // 테스트용 다른 유저 아이디 저장
        unauthorizedUserId = other.userId!!

        val a =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "T",
                    null,
                    null,
                    100L,
                    100L,
                    null,
                    10,
                    AuctionStatus.WON,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    0L,
                    null,
                ),
            )

        val o =
            orderRepository.save(
                Order(
                    auction = a,
                    bidder = buyer,
                    seller = seller,
                    finalPrice = 1000L,
                    shippingAddress = "A",
                    createdAt = LocalDateTime.now(),
                ),
            )

        orderId = o.orderId
    }

    @Test
    @DisplayName("구매자가 아닌 유저가 결제를 시도하면 ACCESS_DENIED(403-1)가 발생한다")
    fun payOrder_Unauthorized_Error() {
        assertThatThrownBy {
            orderFacade.payOrder(orderId, "imp_unauthorized_test", PaymentProvider.PORTONE_V2, unauthorizedUserId)
        }.isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ACCESS_DENIED.message)
    }

    @Test
    @DisplayName("배송 정보 입력 시 '기본 배송지로 저장' 옵션이 true이면 유저 정보도 업데이트된다")
    fun updateAddress_WithSaveAsDefault() {
        // Given
        val request = OrderAddressRequest("새로운 집 주소", true)
        val buyer = userRepository.findByEmail("b_f@t.com")!!

        // When
        orderFacade.updateAddress(orderId, request, buyer.userId!!)

        // Then: 주문 배송지 및 유저 기본 주소 확인
        val order = orderRepository.findById(orderId).get()
        val updatedUser = userRepository.findById(buyer.userId!!).get()

        assertThat(order.shippingAddress).isEqualTo("새로운 집 주소")
        assertThat(updatedUser.address).isEqualTo("새로운 집 주소")
    }

    @Test
    @DisplayName("주문 참여자(구매자/판매자)가 아닌 제3자가 주문 상세를 조회하면 예외가 발생한다")
    fun getOrder_Unauthorized_Error() {
        assertThatThrownBy {
            orderFacade.getOrder(orderId, unauthorizedUserId)
        }.isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ACCESS_DENIED.message)
    }
}
