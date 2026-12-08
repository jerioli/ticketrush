package com.ticketrush.payments.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.common.idempotency.IdempotencyService;
import com.ticketrush.payments.api.dto.PaymentResponse;
import com.ticketrush.payments.application.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reservations/{reservationId}/payment")
public class PaymentController {

    private final PaymentService paymentService;
    private final IdempotencyService idempotencyService;

    public PaymentController(
            PaymentService paymentService,
            IdempotencyService idempotencyService
    ) {
        this.paymentService = paymentService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public PaymentResponse confirm(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID reservationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        return idempotencyService.execute(
                principal.getId(),
                idempotencyKey,
                "POST",
                "/api/v1/reservations/" + reservationId + "/payment",
                Map.of("reservationId", reservationId.toString()),
                HttpStatus.OK.value(),
                PaymentResponse.class,
                () -> paymentService.confirm(principal.getId(), reservationId, idempotencyKey)
        );
    }
}
