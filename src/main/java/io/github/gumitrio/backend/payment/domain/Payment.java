package io.github.gumitrio.backend.payment.domain;

import io.github.gumitrio.backend.order.domain.Order;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Column(nullable = false)
    private int amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentStatus status;

    @Column(length = 50)
    private String transactionId;

    private LocalDateTime paidAt;

    private LocalDateTime canceledAt;

    public static Payment approve(Order order, String transactionId) {
        Payment payment = new Payment();
        payment.order = order;
        payment.amount = order.getTotalPrice();
        payment.status = PaymentStatus.APPROVED;
        payment.transactionId = transactionId;
        payment.paidAt = LocalDateTime.now();
        return payment;
    }

    public static Payment fail(Order order) {
        Payment payment = new Payment();
        payment.order = order;
        payment.amount = order.getTotalPrice();
        payment.status = PaymentStatus.FAILED;
        return payment;
    }

    public void cancel() {
        if (status != PaymentStatus.APPROVED) throw new IllegalStateException("승인된 결제만 취소할 수 있습니다.");
        this.status = PaymentStatus.CANCELED;
        this.canceledAt = LocalDateTime.now();
    }
}
