package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.event.ImageUploadEvent
import com.team8.backend.domain.auction.queue.AuctionDelayQueueManager
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.AuctionDomainService
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.order.queue.OrderDelayQueueManager
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.util.Optional
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.mockStatic
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import org.springframework.transaction.support.TransactionSynchronizationManager

@ExtendWith(MockitoExtension::class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
internal class AuctionFacadeImplTest {
    @Mock
    private lateinit var auctionDomainService: AuctionDomainService

    @Mock
    private lateinit var imageService: ImageService

    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var eventPublisher: ApplicationEventPublisher

    @Mock
    private lateinit var auctionRepository: AuctionRepository

    @Mock
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var auctionDelayQueueManager: AuctionDelayQueueManager

    @Mock
    private lateinit var orderDelayQueueManager: OrderDelayQueueManager

    @InjectMocks
    private lateinit var auctionFacade: AuctionFacadeImpl

    @Nested
    @DisplayName("1. 경매 생성 (createAuction)")
    inner class CreateAuction {
        @Test
        @DisplayName("성공: 이미지 업로드 후 경매를 저장하고 롤백 이벤트를 발행한다")
        fun success() {
            // Given
            val userId = 1L
            val request = mock<AuctionCreateRequest>()
            val image = mock<ImageFile>()
            val seller = mock<User>()
            val auction = mock<Auction>()

            whenever(imageService.upload(any(), any())).thenReturn("http://s3.url")
            whenever(userRepository.findById(userId)).thenReturn(Optional.of(seller))
            whenever(request.toEntity(seller, "http://s3.url")).thenReturn(auction)
            whenever(auctionDomainService.save(auction)).thenReturn(auction)
            whenever(auction.endedAt).thenReturn(
                java.time.LocalDateTime
                    .now()
                    .plusDays(1),
            )
            whenever(auction.id).thenReturn(100L)

            mockStatic(TransactionSynchronizationManager::class.java).use { mockedStatic ->
                mockedStatic
                    .`when`<Boolean> { TransactionSynchronizationManager.isSynchronizationActive() }
                    .thenReturn(true)
                mockedStatic
                    .`when`<Void> { TransactionSynchronizationManager.registerSynchronization(any()) }
                    .thenAnswer { null }

                // When
                auctionFacade.createAuction(userId, request, image)

                // Then
                verify(imageService).upload(image, "auction")
                verify(eventPublisher).publishEvent(any<ImageUploadEvent>())
                verify(auctionDomainService).save(auction)
                mockedStatic.verify({ TransactionSynchronizationManager.registerSynchronization(any()) }, times(1))
            }
        }
    }

    @Nested
    @DisplayName("2. 경매 삭제 (deleteAuction)")
    inner class DeleteAuction {
        @Test
        @DisplayName("성공: 본인 확인 및 입찰자 부재 확인 후 데이터와 이미지를 삭제한다")
        fun success() {
            // Given
            val userId = 1L
            val auctionId = 100L
            val auction = mock<Auction>()
            val seller = mock<User>()

            whenever(auctionDomainService.getById(auctionId)).thenReturn(auction)
            whenever(auction.seller).thenReturn(seller)
            whenever(seller.userId).thenReturn(userId)
            whenever(auction.lastBidder).thenReturn(null)
            whenever(auction.imageUrl).thenReturn("http://s3.url/img.jpg")

            // When
            auctionFacade.deleteAuction(userId, auctionId)

            // Then
            verify(imageService).delete("http://s3.url/img.jpg")
            verify(auctionDomainService).delete(auction)
        }

        @Test
        @DisplayName("실패: 타인의 경매를 삭제하려 하면 ACCESS_DENIED 예외가 발생한다")
        fun fail_accessDenied() {
            // Given
            val userId = 1L
            val auction = mock<Auction>()
            val otherSeller = mock<User>()

            whenever(auctionDomainService.getById(any())).thenReturn(auction)
            whenever(auction.seller).thenReturn(otherSeller)
            whenever(otherSeller.userId).thenReturn(999L)

            // When & Then
            val exception =
                assertThrows<CustomException> {
                    auctionFacade.deleteAuction(userId, 100L)
                }
            assertThat(exception.errorCode).isEqualTo(ErrorCode.ACCESS_DENIED)
        }
    }

    @Nested
    @DisplayName("3. 경매 수정 (updateAuction)")
    inner class UpdateAuction {
        @Test
        @DisplayName("성공: 이미지만 수정하는 경우 기존 이미지를 삭제하고 새 이미지를 업로드한다")
        fun success_imageUpdate() {
            // Given
            val userId = 1L
            val auction = mock<Auction>()
            val seller = mock<User>()
            val newImage = mock<ImageFile>()

            whenever(auctionDomainService.getById(any())).thenReturn(auction)
            whenever(auction.seller).thenReturn(seller)
            whenever(seller.userId).thenReturn(userId)
            whenever(auction.imageUrl).thenReturn("old-url")
            whenever(imageService.upload(newImage, "auction")).thenReturn("new-url")

            // When
            auctionFacade.updateAuction(userId, 100L, null, newImage)

            // Then
            verify(imageService).upload(newImage, "auction")
            verify(imageService).delete("old-url")
            verify(auction).update(any())
        }
    }

    @Nested
    @DisplayName("4. 경매 마감 (closeAuction)")
    inner class CloseAuction {
        @Test
        @DisplayName("성공: 마감 시 낙찰자가 있으면 주문을 생성하고 웹소켓 이벤트를 예약한다")
        fun success_withWinner() {
            // Given
            val auctionId = 1L
            val auction = mock<Auction>()
            val winner = mock<User>()

            whenever(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(auction)
            whenever(auction.status).thenReturn(AuctionStatus.ONGOING, AuctionStatus.WON)
            whenever(auction.winner).thenReturn(winner)
            whenever(auction.currentPrice).thenReturn(50000L)
            whenever(auction.id).thenReturn(auctionId)

            val order = mock<com.team8.backend.domain.order.entity.Order>()
            whenever(orderService.createOrder(eq(auction), eq(winner), eq(50000L))).thenReturn(order)
            whenever(order.orderId).thenReturn(777L)
            whenever(order.paymentDeadline).thenReturn(
                java.time.LocalDateTime
                    .now()
                    .plusHours(1),
            )

            mockStatic(TransactionSynchronizationManager::class.java).use { mockedStatic ->
                mockedStatic.`when`<Boolean> { TransactionSynchronizationManager.isSynchronizationActive() }.thenReturn(
                    true,
                )
                mockedStatic
                    .`when`<Void> {
                        TransactionSynchronizationManager.registerSynchronization(
                            any(),
                        )
                    }.thenAnswer { null }

                // When
                auctionFacade.closeAuction(auctionId)

                // Then
                verify(auction).close()
                verify(orderService).createOrder(eq(auction), eq(winner), eq(50000L))
                mockedStatic.verify({ TransactionSynchronizationManager.registerSynchronization(any()) }, times(1))
            }
        }
    }
}
