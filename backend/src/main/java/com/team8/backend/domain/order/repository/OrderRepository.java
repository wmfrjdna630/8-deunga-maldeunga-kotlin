package com.team8.backend.domain.order.repository;

import com.team8.backend.domain.order.entity.Order;
import com.team8.backend.domain.order.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long>, OrderRepositoryCustom {

    // 마이페이지 주문 조회는 OrderRepositoryCustom 구현체가 담당하지만,
    // 아래 JPQL 메서드들은 기존 조회 경로에서도 목록과 전체 건수를 함께 받을 수 있도록 Page/countQuery 형태를 유지합니다.
    
    // 결제 기한 만료 주문 조회
    List<Order> findByStatusAndPaymentDeadlineBefore(OrderStatus status, LocalDateTime now);

    // 발송 기한 만료 주문 조회
    List<Order> findByStatusAndDeliveryDeadlineBefore(OrderStatus status, LocalDateTime now);

    // 사용자 거래 내역 조회 (구매/판매 통합)
    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE o.bidder.userId = :userId " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE o.bidder.userId = :userId"
    )
    Page<Order> findAllByBidder_UserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE o.bidder.userId = :userId " +
                    "AND o.status IN :statuses " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE o.bidder.userId = :userId " +
                    "AND o.status IN :statuses"
    )
    Page<Order> findAllByBidder_UserIdAndStatusInOrderByCreatedAtDesc(
            @Param("userId") Long userId,
            @Param("statuses") Collection<OrderStatus> statuses,
            Pageable pageable
    );

    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE o.seller.userId = :userId " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE o.seller.userId = :userId"
    )
    Page<Order> findAllBySeller_UserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE o.seller.userId = :userId " +
                    "AND o.status IN :statuses " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE o.seller.userId = :userId " +
                    "AND o.status IN :statuses"
    )
    Page<Order> findAllBySeller_UserIdAndStatusInOrderByCreatedAtDesc(
            @Param("userId") Long userId,
            @Param("statuses") Collection<OrderStatus> statuses,
            Pageable pageable
    );

    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE o.bidder.userId = :userId OR o.seller.userId = :userId " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE o.bidder.userId = :userId OR o.seller.userId = :userId"
    )
    Page<Order> findAllByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query(
            value = "SELECT o FROM Order o " +
                    "JOIN FETCH o.auction " +
                    "WHERE (o.bidder.userId = :userId OR o.seller.userId = :userId) " +
                    "AND o.status IN :statuses " +
                    "ORDER BY o.createdAt DESC",
            countQuery = "SELECT COUNT(o) FROM Order o " +
                    "WHERE (o.bidder.userId = :userId OR o.seller.userId = :userId) " +
                    "AND o.status IN :statuses"
    )
    Page<Order> findAllByUserIdAndStatusIn(
            @Param("userId") Long userId,
            @Param("statuses") Collection<OrderStatus> statuses,
            Pageable pageable
    );
  
    // [벌크] 미결제 -> 결제 실패 상태로 한 번에 업데이트
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Order o SET o.status = com.team8.backend.domain.order.entity.OrderStatus.NOT_PAID " +
            "WHERE o.status = com.team8.backend.domain.order.entity.OrderStatus.AWAITING_PAYMENT " +
            "AND o.paymentDeadline < :now")
    int updatePaymentTimeouts(@Param("now") LocalDateTime now);
    
    // [벌크] 결제 완료 -> 미출고 상태로 한 번에 업데이트
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Order o SET o.status = com.team8.backend.domain.order.entity.OrderStatus.NOT_DELIVERED " +
            "WHERE o.status = com.team8.backend.domain.order.entity.OrderStatus.PAID " +
            "AND o.deliveryDeadline < :now")
    int updateDeliveryTimeouts(@Param("now") LocalDateTime now);
}
