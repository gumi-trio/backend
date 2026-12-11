package io.github.gumitrio.backend.payment.client;

public interface PaymentClient {

    PaymentResult pay(int amount);

    // 승인된 결제를 취소한다. 취소하지 못하면 예외를 던져 주문 취소 트랜잭션을 롤백한다
    void cancel(String transactionId);
}
