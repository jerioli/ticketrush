package com.ticketrush.payments.api.dto;

import com.ticketrush.payments.PaymentStatus;
import com.ticketrush.tickets.api.dto.TicketResponse;

import java.util.List;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID reservationId,
        String provider,
        String providerPaymentId,
        Long amountMinor,
        String currency,
        PaymentStatus status,
        List<TicketResponse> tickets
) {
}
