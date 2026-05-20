package com.team8.backend.domain.order.service

import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade // 추가
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach // 추가
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyCollection
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mock
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable

@ExtendWith(MockitoExtension::class)
class OrderMyPageServiceUnitTest {
    @Mock
    private lateinit var orderRepository: OrderRepository

    private lateinit var orderFacade: OrderFacade

    @BeforeEach
    fun setUp() {
        orderFacade =
            OrderFacade(
                mock(),
                mock(),
                mock(),
                mock(),
                mock(),
                mock(),
                mock(),
                mock(),
                orderRepository,
            )
    }

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    fun `page가 음수이면 예외가 발생한다`() {
        val userId = 1L

        // [수정] orderFacade 호출로 변경
        assertThatThrownBy { orderFacade.getMyOrders(userId, null, null, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    fun `size가 0이면 예외가 발생한다`() {
        val userId = 1L

        // [수정] orderFacade 호출로 변경
        assertThatThrownBy { orderFacade.getMyOrders(userId, null, null, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    fun `size가 최대값보다 크면 100으로 제한한다`() {
        val userId = 1L
        val emptyPage: Page<OrderResponse> = PageImpl(listOf())
        `when`(
            orderRepository.findMyOrdersByCondition(
                eq(userId),
                eq(OrderHistoryRole.BUYER),
                eq(null),
                anyPageable(),
            ),
        ).thenReturn(emptyPage)

        // [수정] orderService.orderFacade -> orderFacade.getMyOrders로 변경
        orderFacade.getMyOrders(userId, OrderHistoryRole.BUYER, null, 0, 101)

        val pageableCaptor = ArgumentCaptor.forClass(Pageable::class.java)
        verify(orderRepository).findMyOrdersByCondition(
            eq(userId),
            eq(OrderHistoryRole.BUYER),
            eq(null),
            capturePageable(pageableCaptor),
        )
        assertThat(pageableCaptor.value.pageSize).isEqualTo(100)
        assertThat(pageableCaptor.value.pageNumber).isZero()
    }

    @Test
    @DisplayName("filter=ONGOING이면 진행 중 상태 집합을 Repository에 전달한다")
    fun `ongoing filter이면 진행중 상태를 전달한다`() {
        val userId = 1L
        `when`(
            orderRepository.findMyOrdersByCondition(
                eq(userId),
                eq(null),
                anyStatusCollection(),
                anyPageable(),
            ),
        ).thenReturn(PageImpl(listOf()))

        // [수정] orderService.orderFacade -> orderFacade.getMyOrders로 변경
        orderFacade.getMyOrders(userId, null, OrderFilter.ONGOING, 0, 10)

        @Suppress("UNCHECKED_CAST")
        val statusesCaptor = ArgumentCaptor.forClass(Collection::class.java) as ArgumentCaptor<Collection<OrderStatus>>
        verify(orderRepository).findMyOrdersByCondition(
            eq(userId),
            eq(null),
            captureStatusCollection(statusesCaptor),
            anyPageable(),
        )
        assertThat(statusesCaptor.value)
            .containsExactlyInAnyOrder(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING)
    }

    @Test
    @DisplayName("Repository 조회 결과를 그대로 Page<OrderResponse> 형태로 반환한다")
    fun `repository 조회 결과를 page response 형태로 반환한다`() {
        val userId = 1L
        val response = orderResponse(10L, userId, 2L, OrderStatus.PAID)
        val page: Page<OrderResponse> = PageImpl(listOf(response))
        `when`(
            orderRepository.findMyOrdersByCondition(
                eq(userId),
                eq(OrderHistoryRole.BUYER),
                eq(null),
                anyPageable(),
            ),
        ).thenReturn(page)

        // [수정] orderService.orderFacade -> orderFacade.getMyOrders로 변경
        val result: Page<OrderResponse> = orderFacade.getMyOrders(userId, OrderHistoryRole.BUYER, null, 0, 10)

        assertThat(result.content).containsExactly(response)
        assertThat(result.totalElements).isEqualTo(1)
    }

    private fun orderResponse(
        orderId: Long,
        bidderId: Long,
        sellerId: Long,
        status: OrderStatus,
    ): OrderResponse {
        val now = LocalDateTime.of(2026, 1, 1, 12, 0)
        return OrderResponse(
            orderId,
            100L + orderId,
            "테스트 경매",
            "/img.jpg",
            bidderId,
            sellerId,
            1_000L,
            status,
            "Seoul",
            null,
            now,
            null,
            now.plusHours(48),
            null,
            0L,
        )
    }

    private fun anyPageable(): Pageable {
        any(Pageable::class.java)
        return Pageable.unpaged()
    }

    private fun anyStatusCollection(): Collection<OrderStatus> {
        anyCollection<OrderStatus>()
        return emptyList()
    }

    private fun capturePageable(captor: ArgumentCaptor<Pageable>): Pageable {
        captor.capture()
        return Pageable.unpaged()
    }

    private fun captureStatusCollection(captor: ArgumentCaptor<Collection<OrderStatus>>): Collection<OrderStatus> {
        captor.capture()
        return emptyList()
    }
}
