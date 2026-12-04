package io.github.gumitrio.backend.payment.client;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MockPaymentClient {

    private static final int APPROVAL_LIMIT = 1_000_000;

    public PaymentResult pay(int amount) {
        if (amount > APPROVAL_LIMIT) {
            return PaymentResult.reject();
        }
        return PaymentResult.approve(UUID.randomUUID().toString());
    }
}
