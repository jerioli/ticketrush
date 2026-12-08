package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidStatusTransitionException extends AppException {
    public InvalidStatusTransitionException(String from, String to) {
        super(
                HttpStatus.CONFLICT,
                "INVALID_STATUS_TRANSITION",
                "Cannot transition event from " + from + " to " + to
        );
    }
}
