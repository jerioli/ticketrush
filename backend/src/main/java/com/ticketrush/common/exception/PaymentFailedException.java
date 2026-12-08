package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class PaymentFailedException extends AppException {
    public PaymentFailedException(String message) {
        super(HttpStatus.BAD_GATEWAY, "PAYMENT_FAILED", message);
    }
}
