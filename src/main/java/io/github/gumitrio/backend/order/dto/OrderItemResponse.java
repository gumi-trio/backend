package io.github.gumitrio.backend.order.dto;

import io.github.gumitrio.backend.order.domain.OrderItem;

public record OrderItemResponse(Long itemId, String name, int orderPrice, int count) {
    public static OrderItemResponse from(OrderItem orderItem) {
        return new OrderItemResponse(orderItem.getItem().getId(), orderItem.getItem().getName(), orderItem.getOrderPrice(), orderItem.getCount());
    }
}