package io.github.gumitrio.backend.payment.client;

public interface PaymentClient {

    PaymentResult pay(int amount);
}
