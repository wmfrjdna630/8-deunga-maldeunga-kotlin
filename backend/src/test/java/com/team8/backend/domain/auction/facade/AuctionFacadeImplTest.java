package com.team8.backend.domain.auction.facade;

import com.team8.backend.domain.auction.dto.ImageFile;
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest;
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.event.ImageUploadEvent;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.auction.service.AuctionDomainService;
import com.team8.backend.domain.auction.service.ImageService;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuctionFacadeImplTest {

    @Mock private AuctionDomainService auctionDomainService;
    @Mock private ImageService imageService;
    @Mock private UserRepository userRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private AuctionRepository auctionRepository;
    @Mock private OrderService orderService;

    @InjectMocks
    private AuctionFacadeImpl auctionFacade;

    @Nested
    @DisplayName("1. 경매 생성 (createAuction)")
    class CreateAuction {
        @Test
        @DisplayName("성공: 이미지 업로드 후 경매를 저장하고 롤백 이벤트를 발행한다")
        void success() {
            // Given
            Long userId = 1L;
            AuctionCreateRequest request = mock(AuctionCreateRequest.class);
            ImageFile image = mock(ImageFile.class);
            User seller = mock(User.class);
            Auction auction = mock(Auction.class);

            when(imageService.upload(any(), anyString())).thenReturn("http://s3.url");
            when(userRepository.findById(userId)).thenReturn(Optional.of(seller));
            when(request.toEntity(seller, "http://s3.url")).thenReturn(auction);
            when(auctionDomainService.save(auction)).thenReturn(auction);

            // When
            auctionFacade.createAuction(userId, request, image);

            // Then
            verify(imageService).upload(image, "auction");
            verify(eventPublisher).publishEvent(any(ImageUploadEvent.class));
            verify(auctionDomainService).save(auction);
        }
    }

    @Nested
    @DisplayName("2. 경매 삭제 (deleteAuction)")
    class DeleteAuction {
        @Test
        @DisplayName("성공: 본인 확인 및 입찰자 부재 확인 후 데이터와 이미지를 삭제한다")
        void success() {
            // Given
            Long userId = 1L;
            Long auctionId = 100L;
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);

            when(auctionDomainService.getById(auctionId)).thenReturn(auction);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(userId);
            when(auction.getLastBidder()).thenReturn(null);
            when(auction.getImageUrl()).thenReturn("http://s3.url/img.jpg");

            // When
            auctionFacade.deleteAuction(userId, auctionId);

            // Then
            verify(imageService).delete("http://s3.url/img.jpg");
            verify(auctionDomainService).delete(auction);
        }

        @Test
        @DisplayName("실패: 타인의 경매를 삭제하려 하면 ACCESS_DENIED 예외가 발생한다")
        void fail_accessDenied() {
            // Given
            Long userId = 1L;
            Auction auction = mock(Auction.class);
            User otherSeller = mock(User.class);

            when(auctionDomainService.getById(anyLong())).thenReturn(auction);
            when(auction.getSeller()).thenReturn(otherSeller);
            when(otherSeller.getUserId()).thenReturn(999L);

            // When & Then
            assertThatThrownBy(() -> auctionFacade.deleteAuction(userId, 100L))
                    .isInstanceOf(CustomException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ACCESS_DENIED);
        }
    }

    @Nested
    @DisplayName("3. 경매 수정 (updateAuction)")
    class UpdateAuction {
        @Test
        @DisplayName("성공: 이미지만 수정하는 경우 기존 이미지를 삭제하고 새 이미지를 업로드한다")
        void success_imageUpdate() {
            // Given
            Long userId = 1L;
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);
            ImageFile newImage = mock(ImageFile.class);

            when(auctionDomainService.getById(anyLong())).thenReturn(auction);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(userId);
            when(auction.getImageUrl()).thenReturn("old-url");
            when(imageService.upload(newImage, "auction")).thenReturn("new-url");

            // When
            auctionFacade.updateAuction(userId, 100L, null, newImage);

            // Then
            verify(imageService).upload(newImage, "auction");
            verify(imageService).delete("old-url");
            verify(auction).update(any(AuctionUpdateRequest.class));
        }
    }

    @Nested
    @DisplayName("4. 경매 마감 (closeAuction)")
    class CloseAuction {
        @Test
        @DisplayName("성공: 마감 시 낙찰자가 있으면 주문을 생성하고 웹소켓 이벤트를 예약한다")
        void success_withWinner() {
            // Given
            Long auctionId = 1L;
            Auction auction = mock(Auction.class);
            User winner = mock(User.class);

            when(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(Optional.of(auction));
            // AuctionStatus.WON으로 변경되는 것을 명확히 하기 위해 thenReturn 순서 명시
            when(auction.getStatus()).thenReturn(AuctionStatus.ONGOING).thenReturn(AuctionStatus.WON);
            when(auction.getLastBidder()).thenReturn(winner);
            when(auction.getCurrentPrice()).thenReturn(50000L);

            // MockedStatic을 try-with-resources로 감싸 리소스 관리
            try (MockedStatic<TransactionSynchronizationManager> mockedStatic = mockStatic(TransactionSynchronizationManager.class)) {
                mockedStatic.when(TransactionSynchronizationManager::isSynchronizationActive).thenReturn(true);
                // registerSynchronization을 명시적으로 모킹
                mockedStatic.when(() -> TransactionSynchronizationManager.registerSynchronization(any())).thenAnswer(invocation -> null); // doNothing() 대체

                // When
                auctionFacade.closeAuction(auctionId);

                // Then
                verify(auction).close();
                verify(orderService).createOrder(eq(auction), eq(winner), eq(50000L));
                // registerSynchronization이 호출되었는지 검증
                mockedStatic.verify(() -> TransactionSynchronizationManager.registerSynchronization(any()), times(1));
            }
        }
    }
}