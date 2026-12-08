package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidTicketStateException extends AppException {
    public InvalidTicketStateException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_TICKET_STATE", message);
    }
}
