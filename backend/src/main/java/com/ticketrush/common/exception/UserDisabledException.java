package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class UserDisabledException extends AppException {
    public UserDisabledException() {
        super(HttpStatus.FORBIDDEN, "USER_DISABLED", "This account is disabled");
    }
}
