package io.github.gumitrio.backend.payment.client;

public record PaymentResult(boolean approved, String transactionId) {

    public static PaymentResult approve(String transactionId) {
        return new PaymentResult(true, transactionId);
    }

    public static PaymentResult reject() {
        return new PaymentResult(false, null);
    }
}
