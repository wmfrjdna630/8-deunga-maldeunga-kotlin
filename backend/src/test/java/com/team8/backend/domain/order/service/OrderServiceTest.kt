package com.team8.backend.domain.order.service

import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.BDDMockito.given
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import java.util.*

@ExtendWith(MockitoExtension::class)
class OrderServiceTest {

    @InjectMocks
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var orderRepository: OrderRepository

    @Test
    @DisplayName("주문 조회 시 ID가 존재하지 않으면 ORDER_NOT_FOUND(400-11) 에러를 던진다")
    fun getOrderOrThrow_NotFound() {
        // Given
        val invalidOrderId = 1L
        given(orderRepository.findById(invalidOrderId)).willReturn(Optional.empty())

        // When & Then
        assertThatThrownBy {
            orderService.getOrderOrThrow(invalidOrderId)
        }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ORDER_NOT_FOUND.message)
    }
}
