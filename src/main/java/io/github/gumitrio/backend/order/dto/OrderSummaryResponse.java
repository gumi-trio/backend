package io.github.gumitrio.backend.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderItem;
import io.github.gumitrio.backend.order.domain.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

public record OrderSummaryResponse(Long orderId, String representativeItemName, int totalPrice, OrderStatus status,
                                   @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime orderDate) {
    public static OrderSummaryResponse from(Order order) {
        List<OrderItem> orderItems = order.getOrderItems();
        String firstName = orderItems.getFirst().getItem().getName();
        String representativeItemName = orderItems.size() == 1 ? firstName : firstName + " 외 " + (orderItems.size() - 1) + "건";

        return new OrderSummaryResponse(order.getId(), representativeItemName, order.getTotalPrice(), order.getStatus(), order.getOrderDate());
    }
}
