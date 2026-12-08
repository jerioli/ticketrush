package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class SeatInventoryException extends AppException {
    public SeatInventoryException(String message) {
        super(HttpStatus.CONFLICT, "SEAT_INVENTORY_ERROR", message);
    }
}
