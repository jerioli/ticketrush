package com.ticketrush.payments.application;

import java.util.UUID;

public interface PaymentProvider {

    PaymentResult charge(
            UUID reservationId,
            long amountMinor,
            String currency,
            String idempotencyKey
    );
}
