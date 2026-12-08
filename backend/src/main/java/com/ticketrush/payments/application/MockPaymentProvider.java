package com.ticketrush.payments.application;

import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class MockPaymentProvider implements PaymentProvider {

    @Override
    public PaymentResult charge(
            UUID reservationId,
            long amountMinor,
            String currency,
            String idempotencyKey
    ) {
        return new PaymentResult("MOCK", "mock_" + reservationId, "SUCCEEDED");
    }
}
