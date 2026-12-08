package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidEventStateException extends AppException {
    public InvalidEventStateException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_EVENT_STATE", message);
    }

    public InvalidEventStateException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
