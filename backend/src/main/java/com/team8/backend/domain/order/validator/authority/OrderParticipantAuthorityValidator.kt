package com.team8.backend.domain.order.validator.authority

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// [참여자] 권한 체크
@Component
class OrderParticipantAuthorityValidator {
    fun validate(
        order: Order,
        userId: Long,
    ) {
        if (!order.isParticipant(userId)) {
            throw CustomException(ErrorCode.ACCESS_DENIED) // 403-1
        }
    }
}
