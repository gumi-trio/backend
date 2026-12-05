package io.github.gumitrio.backend.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.payment.domain.Payment;
import io.github.gumitrio.backend.payment.domain.PaymentStatus;

import java.time.LocalDateTime;

public record PaymentResponse(Long paymentId, int amount, PaymentStatus status,
                              @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime paidAt) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getAmount(), payment.getStatus(), payment.getPaidAt());
    }
}
