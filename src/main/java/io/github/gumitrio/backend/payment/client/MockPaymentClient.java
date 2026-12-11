package io.github.gumitrio.backend.payment.client;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MockPaymentClient implements PaymentClient {

    @Override
    public PaymentResult pay(int amount) {
        return PaymentResult.approve(UUID.randomUUID().toString());
    }

    @Override
    public void cancel(String transactionId) {
        // Mock 결제는 항상 취소에 성공한다
    }
}
