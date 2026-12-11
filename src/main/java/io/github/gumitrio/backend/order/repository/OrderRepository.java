package io.github.gumitrio.backend.order.repository;

import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByMemberId(Long memberId, Pageable pageable);
    Page<Order> findByMemberIdAndStatus(Long memberId, OrderStatus status, Pageable pageable);

    // ORDER일 때만 CANCEL로 바꾼다. 같은 주문을 동시에 두 번 취소하면 한 요청만 1을 받고 나머지는 0을 받는다
    @Modifying
    @Query("""
            update Order o
               set o.status = io.github.gumitrio.backend.order.domain.OrderStatus.CANCEL
             where o.id = :orderId
               and o.status = io.github.gumitrio.backend.order.domain.OrderStatus.ORDER
            """)
    int cancelIfOrdered(@Param("orderId") Long orderId);
}
