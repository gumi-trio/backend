package io.github.gumitrio.backend.order.repository;

import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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

    /// # 전체 주문 검색 (관리자)
    ///
    /// 값이 있는 조건만 적용함. `status`가 `null`이면 상태 조건이 빠지고,
    /// `memberName`이 빈 문자열이면 `like '%%'`가 되어 모든 이름이 통과함
    /// 회원 이름을 꺼낼 때 주문마다 쿼리가 나가지 않도록 `@EntityGraph`로 같이 가져옴
    @EntityGraph(attributePaths = "member")
    @Query("""
            select o
              from Order o
             where o.member.name like concat('%', :memberName, '%')
               and (:status is null or o.status = :status)
            """)
    Page<Order> search(@Param("memberName") String memberName, @Param("status") OrderStatus status, Pageable pageable);
}
