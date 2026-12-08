package com.ticketrush.reservations.application;

import com.ticketrush.reservations.ReservationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class ReservationExpiryJob {

    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;

    public ReservationExpiryJob(
            ReservationRepository reservationRepository,
            ReservationService reservationService
    ) {
        this.reservationRepository = reservationRepository;
        this.reservationService = reservationService;
    }

    @Scheduled(fixedDelayString = "${app.reservation.expiry-scan-ms:5000}")
    public void expireReservations() {
        List<UUID> expiredReservationIds = reservationRepository.findExpiredActiveIds(100);
        for (UUID reservationId : expiredReservationIds) {
            reservationService.expireOne(reservationId);
        }
    }
}
