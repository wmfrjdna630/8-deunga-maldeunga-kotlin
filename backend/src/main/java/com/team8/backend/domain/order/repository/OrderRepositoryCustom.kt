package com.team8.backend.domain.order.repository

import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import kotlin.jvm.JvmSuppressWildcards

interface OrderRepositoryCustom {

    // role/status 조합을 메서드 이름으로 모두 만들지 않고,
    // Custom 구현체에서 Querydsl 동적 조건으로 처리합니다.
    fun findMyOrdersByCondition(
        userId: Long?,
        // OrderRepository 코틀린 변환 대응을 위해 Java @Nullable을 Kotlin nullable 타입으로 표현합니다.
        role: OrderHistoryRole?,
        statuses: Collection<@JvmSuppressWildcards OrderStatus>?,
        pageable: Pageable,
    ): Page<OrderResponse>
}
