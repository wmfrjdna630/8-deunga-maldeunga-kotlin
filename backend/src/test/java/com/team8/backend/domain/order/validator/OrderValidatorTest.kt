package com.team8.backend.domain.order.validator

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.validator.address.AddressStatusStrategy
import com.team8.backend.domain.order.validator.payment.PaymentAddressStrategy
import com.team8.backend.domain.order.validator.payment.PaymentAlreadyPaidStrategy
import com.team8.backend.domain.order.validator.payment.PaymentDeadlineStrategy
import com.team8.backend.domain.order.validator.payment.PaymentStatusStrategy
import com.team8.backend.domain.order.validator.shipping.ShippingAddressStrategy
import com.team8.backend.domain.order.validator.shipping.ShippingDeadlineStrategy
import com.team8.backend.domain.order.validator.shipping.ShippingDuplicateStrategy
import com.team8.backend.domain.order.validator.shipping.ShippingStatusStrategy
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.mock

internal class OrderValidatorTest {
    @Test
    @DisplayName("결제 상태 검증: AWAITING_PAYMENT 상태이면 검증을 통과한다")
    fun validate_PaymentStatus_Success() {
        val strategy = PaymentStatusStrategy()
        val order = mock(Order::class.java)
        given(order.status).willReturn(OrderStatus.AWAITING_PAYMENT)

        Assertions
            .assertThatCode { strategy.validate(order) }
            .doesNotThrowAnyException()
    }

    @Test
    @DisplayName("결제: 이미 결제된 상태인 경우 INVALID_ORDER_STATE 에러")
    fun validate_PaymentStatus() {
        val strategy = PaymentStatusStrategy()
        val order = mock(Order::class.java)
        given(order.status).willReturn(OrderStatus.PAID)
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.INVALID_ORDER_STATE.message)
    }

    @Test
    @DisplayName("중복 결제 검증: 이미 결제된 주문(isAlreadyPaid=true)이면 ALREADY_PAID 에러가 발생한다")
    fun validate_PaymentAlreadyPaid_Fail() {
        val strategy = PaymentAlreadyPaidStrategy()
        val order = mock(Order::class.java)
        given(order.isAlreadyPaid).willReturn(true)

        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.ALREADY_PAID.message)
    }

    @Test
    @DisplayName("결제: 배송지 정보가 누락된 경우 SHIPPING_ADDRESS_MISSING 에러")
    fun validate_PaymentAddress() {
        val strategy = PaymentAddressStrategy()
        val order = mock(Order::class.java)
        given(order.shippingAddress).willReturn(null)
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.SHIPPING_ADDRESS_MISSING.message)
    }

    @Test
    @DisplayName("결제: 48시간 만료된 경우 PAYMENT_EXPIRED 에러")
    fun validate_PaymentDeadline() {
        val strategy = PaymentDeadlineStrategy()
        val order = mock(Order::class.java)
        given(order.paymentDeadline).willReturn(LocalDateTime.now().minusSeconds(1))
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.PAYMENT_EXPIRED.message)
    }

    @Test
    @DisplayName("배송: 결제 대기 중일 때 송장 등록 시 INVALID_ORDER_STATE 에러")
    fun validate_ShippingStatus() {
        val strategy = ShippingStatusStrategy()
        val order = mock(Order::class.java)
        given(order.status).willReturn(OrderStatus.AWAITING_PAYMENT)
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.INVALID_ORDER_STATE.message)
    }

    @Test
    @DisplayName("배송: 이미 송장이 등록된 경우 TRACKING_ALREADY_EXISTS 에러")
    fun validate_ShippingDuplicate() {
        val strategy = ShippingDuplicateStrategy()
        val order = mock(Order::class.java)
        given(order.trackingNumber).willReturn("EXIST_NUMBER")
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.TRACKING_ALREADY_EXISTS.message)
    }

    @Test
    @DisplayName("배송: 발송 기한(72H) 만료된 경우 DELIVERY_EXPIRED 에러")
    fun validate_ShippingDeadline() {
        val strategy = ShippingDeadlineStrategy()
        val order = mock(Order::class.java)
        given(order.deliveryDeadline).willReturn(LocalDateTime.now().minusSeconds(1))
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.DELIVERY_EXPIRED.message)
    }

    @Test
    @DisplayName("배송 전략: 배송지 정보가 없는 상태에서 송장 등록 시 SHIPPING_ADDRESS_MISSING 발생")
    fun validate_ShippingAddress_Error() {
        val strategy = ShippingAddressStrategy()
        val order = mock(Order::class.java)
        given(order.shippingAddress).willReturn(null)

        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.SHIPPING_ADDRESS_MISSING.message)
    }

    @Test
    @DisplayName("주소: 배송 시작 후 주소 수정 시 SHIPPING_ALREADY_STARTED 에러")
    fun validate_AddressStatus() {
        val strategy = AddressStatusStrategy()
        val order = mock(Order::class.java)
        given(order.isAddressUpdateEligible).willReturn(false)
        assertThatThrownBy { strategy.validate(order) }
            .isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.SHIPPING_ALREADY_STARTED.message)
    }
}
