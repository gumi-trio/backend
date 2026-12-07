package io.github.gumitrio.backend.order.domain;

import io.github.gumitrio.backend.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders",
        indexes = {
                @Index(name = "idx_orders_member_date", columnList = "member_id, order_date"),
                @Index(name = "idx_orders_status", columnList = "status")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @OneToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL)
    @JoinColumn(name = "delivery_id", nullable = false, unique = true)
    private Delivery delivery;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderItem> orderItems = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrderStatus status;

    @Column(nullable = false)
    private int totalPrice;

    @Column(nullable = false)
    private LocalDateTime orderDate;

    public static Order create(Member member, Delivery delivery, List<OrderItem> orderItems) {
        if (orderItems.isEmpty()) throw new IllegalArgumentException("주문 상품이 1개 이상이어야 합니다.");

        Order order = new Order();
        order.member = member;
        order.delivery = delivery;
        for (OrderItem orderItem : orderItems) {
            order.orderItems.add(orderItem);
            orderItem.assignOrder(order);
            order.totalPrice += orderItem.getTotalPrice();
        }
        order.status = OrderStatus.ORDER;
        order.orderDate = LocalDateTime.now();
        return order;
    }

    public void cancel() {
        if (status == OrderStatus.CANCEL) throw new IllegalStateException("이미 취소된 주문입니다.");
        this.status = OrderStatus.CANCEL;
    }
}
