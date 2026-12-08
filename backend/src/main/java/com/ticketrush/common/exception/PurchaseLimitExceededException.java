package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class PurchaseLimitExceededException extends AppException {
    public PurchaseLimitExceededException(String message) {
        super(HttpStatus.CONFLICT, "PURCHASE_LIMIT_EXCEEDED", message);
    }
}
