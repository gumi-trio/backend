package io.github.gumitrio.backend.order.exception;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import lombok.Getter;

@Getter
public class PaymentFailedException extends BusinessException {
    private final Long orderId;

    public PaymentFailedException(Long orderId) {
        super(ErrorCode.PAYMENT_FAILED);
        this.orderId = orderId;
    }
}
