package io.github.gumitrio.backend.order.repository;

import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByMemberId(Long memberId, Pageable pageable);
    Page<Order> findByMemberIdAndStatus(Long memberId, OrderStatus status, Pageable pageable);
}
