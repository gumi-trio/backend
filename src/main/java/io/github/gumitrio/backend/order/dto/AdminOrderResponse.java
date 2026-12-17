package io.github.gumitrio.backend.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;

import java.time.LocalDateTime;

/// # 전체 주문 조회의 한 줄 (관리자)
///
/// 내 주문 목록과 달리 누구의 주문인지 알 수 있게 회원 이름이 들어감
public record AdminOrderResponse(Long orderId, String memberName, int totalPrice, OrderStatus status,
                                 @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime orderDate) {
    public static AdminOrderResponse from(Order order) {
        return new AdminOrderResponse(order.getId(), order.getMember().getName(), order.getTotalPrice(), order.getStatus(), order.getOrderDate());
    }
}
