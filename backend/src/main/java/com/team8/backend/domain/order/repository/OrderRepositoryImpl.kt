package com.team8.backend.domain.order.repository

import com.querydsl.core.BooleanBuilder
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import com.team8.backend.domain.auction.entity.QAuction
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.entity.QOrder
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import kotlin.jvm.JvmSuppressWildcards

class OrderRepositoryImpl(
    private val queryFactory: JPAQueryFactory,
) : OrderRepositoryCustom {
    override fun findMyOrdersByCondition(
        userId: Long?,
        role: OrderHistoryRole?,
        statuses: Collection<@JvmSuppressWildcards OrderStatus>?,
        pageable: Pageable,
    ): Page<OrderResponse> {
        val order = QOrder.order
        val auction = QAuction.auction
        // role/status 조건은 필요한 경우에만 붙이고 content/count 조회는 같은 조건을 재사용합니다.
        val where = buildWhereCondition(order, userId, role, statuses)

        // 목록 화면에 필요한 필드만 OrderResponse로 바로 조회합니다.
        val content =
            queryFactory
                .select(
                    Projections.constructor(
                        OrderResponse::class.java,
                        order.orderId,
                        auction.auctionId,
                        auction.title,
                        auction.imageUrl,
                        order.bidder.userId,
                        order.seller.userId,
                        order.finalPrice,
                        order.status,
                        order.shippingAddress,
                        order.trackingNumber,
                        order.createdAt,
                        order.paidAt,
                        order.paymentDeadline,
                        order.deliveryDeadline,
                        order.version,
                    ),
                ).from(order)
                .join(order.auction, auction)
                .where(where)
                .orderBy(order.createdAt.desc())
                .offset(pageable.offset)
                .limit(pageable.pageSize.toLong())
                .fetch()

        // content와 같은 조건으로 count해야 PageResponse의 전체 건수가 어긋나지 않습니다.
        val total =
            queryFactory
                .select(order.count())
                .from(order)
                .where(where)
                .fetchOne()

        return PageImpl(content, pageable, total ?: 0L)
    }

    private fun buildWhereCondition(
        order: QOrder,
        userId: Long?,
        role: OrderHistoryRole?,
        statuses: Collection<@JvmSuppressWildcards OrderStatus>?,
    ): BooleanBuilder {
        val builder = BooleanBuilder()

        if (role == OrderHistoryRole.BUYER) {
            // BUYER는 입찰자 기준, SELLER는 판매자 기준으로 거래 내역을 조회합니다.
            builder.and(order.bidder.userId.eq(userId))
        } else if (role == OrderHistoryRole.SELLER) {
            builder.and(order.seller.userId.eq(userId))
        } else {
            // role이 없으면 사용자가 구매자 또는 판매자로 참여한 모든 거래를 마이페이지에 노출합니다.
            builder.and(
                order.bidder.userId
                    .eq(userId)
                    .or(order.seller.userId.eq(userId)),
            )
        }

        if (statuses != null && statuses.isNotEmpty()) {
            // filter 값에서 변환된 status 목록이 있을 때만 상태 조건을 추가합니다.
            builder.and(order.status.`in`(statuses))
        }

        return builder
    }
}
