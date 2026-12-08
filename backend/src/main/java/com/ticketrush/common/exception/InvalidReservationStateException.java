package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidReservationStateException extends AppException {
    public InvalidReservationStateException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_RESERVATION_STATE", message);
    }
}
