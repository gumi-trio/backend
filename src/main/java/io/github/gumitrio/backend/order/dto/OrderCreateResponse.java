package io.github.gumitrio.backend.order.dto;

import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.payment.domain.Payment;

public record OrderCreateResponse(Long orderId, OrderStatus status, int totalPrice, Long paymentId) {
    public static OrderCreateResponse of(Order order, Payment payment) {
        return new OrderCreateResponse(order.getId(), order.getStatus(), order.getTotalPrice(), payment.getId());
    }
}
