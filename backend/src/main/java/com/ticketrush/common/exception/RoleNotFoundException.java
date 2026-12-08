package com.ticketrush.common.exception;

import org.springframework.http.HttpStatus;

public class RoleNotFoundException extends AppException {
    public RoleNotFoundException(String roleName) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "ROLE_NOT_FOUND", "Required role is missing: " + roleName);
    }
}
