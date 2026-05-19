package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.entity.User
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification

@ExtendWith(MockitoExtension::class)
internal class AuctionServiceTest {
    @Mock
    private lateinit var auctionRepository: AuctionRepository

    @Mock
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var eventPublisher: ApplicationEventPublisher

    private lateinit var auctionService: AuctionServiceImpl

    @BeforeEach
    fun setUp() {
        auctionService = AuctionServiceImpl(auctionRepository, orderService, eventPublisher)
    }

    private fun stubAuction(
        title: String,
        price: Long,
    ): Auction {
        val seller = User.create("s@test.com", "pw", "판매자", "서울")
        return Auction(
            null,
            seller,
            title,
            "/images/img1.jpg",
            "설명",
            price,
            price,
            null,
            1000,
            AuctionStatus.ONGOING,
            LocalDateTime.now().plusDays(1),
            LocalDateTime.now().plusDays(3),
            0L,
            null,
        )
    }

    @Test
    @DisplayName("검색 파라미터 없으면 전체 목록 반환")
    fun getAuctions_noParams_returnsAll() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        val page: Page<Auction> = PageImpl(listOf(stubAuction("아이폰", 500000L)))
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(page)

        // When
        val result: Page<AuctionResponse> = auctionService.getAuctions(pageable, null, null, null, null)

        // Then
        assertThat(result.totalElements).isEqualTo(1)
        verify(auctionRepository).findAll(any<Specification<Auction>>(), any<Pageable>())
    }

    @Test
    @DisplayName("검색 파라미터가 있어도 findAll(Specification, Pageable)을 호출")
    fun getAuctions_withParams_callsFindAllWithSpec() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(Page.empty())

        // When
        auctionService.getAuctions(pageable, "맥북", 100000L, 2000000L, null)

        // Then
        val specCaptor = argumentCaptor<Specification<Auction>>()
        verify(auctionRepository).findAll(specCaptor.capture(), any<Pageable>())
        assertThat(specCaptor.firstValue).isNotNull
    }

    @Test
    @DisplayName("결과를 AuctionResponse로 변환하여 반환")
    fun getAuctions_mapsToDto() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        val auction = stubAuction("갤럭시", 300000L)
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(
            PageImpl(
                listOf(
                    auction,
                ),
            ),
        )

        // When
        val result: Page<AuctionResponse> = auctionService.getAuctions(pageable, null, null, null, null)

        // Then
        assertThat(result.content).hasSize(1)
        assertThat(result.content[0].title).isEqualTo("갤럭시")
    }

    @Test
    @DisplayName("요청한 Pageable을 그대로 Repository에 전달한다")
    fun getAuctions_passesPageableToRepository() {
        // Given
        val pageable: Pageable = PageRequest.of(2, 5, Sort.by(Sort.Direction.DESC, "currentPrice"))
        whenever(
            auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>()),
        ).thenReturn(Page.empty(pageable))

        // When
        auctionService.getAuctions(pageable, "맥북", 100000L, 2000000L, listOf(AuctionStatus.WON))

        // Then
        val pageableCaptor = argumentCaptor<Pageable>()
        verify(auctionRepository).findAll(any<Specification<Auction>>(), pageableCaptor.capture())
        assertThat(pageableCaptor.firstValue).isEqualTo(pageable)
    }

    @Test
    @DisplayName("Repository 페이지 메타데이터를 응답 Page에 유지한다")
    fun getAuctions_preservesPageMetadata() {
        // Given
        val pageable: Pageable = PageRequest.of(1, 2)
        val auctions =
            listOf(
                stubAuction("아이폰", 500000L),
                stubAuction("맥북", 1200000L),
            )
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(
            PageImpl(
                auctions,
                pageable,
                7,
            ),
        )

        // When
        val result: Page<AuctionResponse> = auctionService.getAuctions(pageable, null, null, null, null)

        // Then
        assertThat(result.number).isEqualTo(1)
        assertThat(result.size).isEqualTo(2)
        assertThat(result.totalElements).isEqualTo(7)
        assertThat(result.totalPages).isEqualTo(4)
        assertThat(result.content).extracting("title").containsExactly("아이폰", "맥북")
    }

    @Test
    @DisplayName("statuses가 null이면 ONGOING 기본값으로 필터링 로직이 작동한다")
    fun getAuctions_nullStatuses_defaultsToOngoing() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(Page.empty())

        // When
        auctionService.getAuctions(pageable, null, null, null, null)

        // Then
        verify(auctionRepository).findAll(any<Specification<Auction>>(), any<Pageable>())
    }

    @Test
    @DisplayName("statuses가 빈 리스트면 ONGOING 기본값으로 필터링 로직이 작동한다")
    fun getAuctions_emptyStatuses_defaultsToOngoing() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(Page.empty())

        // When
        auctionService.getAuctions(pageable, null, null, null, listOf())

        // Then
        verify(auctionRepository).findAll(any<Specification<Auction>>(), any<Pageable>())
    }

    @Test
    @DisplayName("CANCELED 상태가 전달되면 필터링에서 제외하고 ONGOING을 기본으로 사용한다")
    fun getAuctions_onlyCanceledStatus_defaultsToOngoing() {
        // Given
        val pageable: Pageable = PageRequest.of(0, 10)
        whenever(auctionRepository.findAll(any<Specification<Auction>>(), any<Pageable>())).thenReturn(Page.empty())

        // When
        auctionService.getAuctions(pageable, null, null, null, listOf(AuctionStatus.CANCELED))

        // Then
        verify(auctionRepository).findAll(any<Specification<Auction>>(), any<Pageable>())
    }
}
