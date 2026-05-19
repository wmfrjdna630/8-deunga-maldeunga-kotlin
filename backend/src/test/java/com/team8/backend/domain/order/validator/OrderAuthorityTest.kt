package com.team8.backend.domain.order.validator

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.validator.authority.BuyerAuthorityValidator
import com.team8.backend.domain.order.validator.authority.OrderParticipantAuthorityValidator
import com.team8.backend.domain.order.validator.authority.SellerAuthorityValidator
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock

internal class OrderAuthorityTest {
    private val buyerValidator = BuyerAuthorityValidator()
    private val sellerValidator = SellerAuthorityValidator()

    @Test
    @DisplayName("구매자 권한: 구매자가 아닌 유저가 접근하면 ACCESS_DENIED 발생")
    fun validate_BuyerAuthority_Fail() {
        val order = mock(Order::class.java)
        val userId = 1L
        given(order.isBuyer(userId)).willReturn(false)

        assertThatThrownBy { buyerValidator.validate(order, userId) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ACCESS_DENIED.message)
    }

    @Test
    @DisplayName("판매자 권한: 판매자가 아닌 유저가 접근하면 ACCESS_DENIED 발생")
    fun validate_SellerAuthority_Fail() {
        val order = mock(Order::class.java)
        val userId = 2L
        given(order.isSeller(userId)).willReturn(false)

        assertThatThrownBy { sellerValidator.validate(order, userId) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ACCESS_DENIED.message)
    }

    @Test
    @DisplayName("참여자 권한: 구매자도 판매자도 아닌 유저가 접근하면 ACCESS_DENIED 발생")
    fun validate_ParticipantAuthority_Fail() {
        val validator = OrderParticipantAuthorityValidator()
        val order = mock(Order::class.java)
        val userId = 3L
        given(order.isParticipant(userId)).willReturn(false)

        assertThatThrownBy { validator.validate(order, userId) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ACCESS_DENIED.message)
    }
}
