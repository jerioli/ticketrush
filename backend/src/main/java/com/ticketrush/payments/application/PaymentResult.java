package com.ticketrush.payments.application;

public record PaymentResult(
        String provider,
        String providerPaymentId,
        String status
) {
}
