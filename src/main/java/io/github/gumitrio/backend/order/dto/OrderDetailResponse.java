package io.github.gumitrio.backend.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.order.domain.Order;
import io.github.gumitrio.backend.order.domain.OrderStatus;
import io.github.gumitrio.backend.payment.domain.Payment;

import java.time.LocalDateTime;
import java.util.List;

public record OrderDetailResponse(Long orderId, OrderStatus status, int totalPrice,
                                  @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime orderDate,
                                  List<OrderItemResponse> orderItems, DeliveryResponse delivery,
                                  PaymentResponse payment) {
    public static OrderDetailResponse of(Order order, Payment payment) {
        return new OrderDetailResponse(order.getId(), order.getStatus(), order.getTotalPrice(), order.getOrderDate(), order.getOrderItems().stream().map(OrderItemResponse::from).toList(), DeliveryResponse.from(order.getDelivery()), PaymentResponse.from(payment));
    }
}
