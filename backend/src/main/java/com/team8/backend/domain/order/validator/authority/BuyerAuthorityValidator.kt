package com.team8.backend.domain.order.validator.authority

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// [구매자] 권한 체크
@Component
class BuyerAuthorityValidator {
    fun validate(
        order: Order,
        userId: Long,
    ) {
        if (!order.isBuyer(userId)) {
            throw CustomException(ErrorCode.ACCESS_DENIED) // 403-1
        }
    }
}
