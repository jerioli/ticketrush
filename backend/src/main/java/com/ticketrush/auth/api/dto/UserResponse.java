package com.ticketrush.auth.api.dto;

import com.ticketrush.rbac.Role;
import com.ticketrush.users.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        String status,
        List<String> roles,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus(),
                user.getRoles().stream().map(Role::getName).sorted().toList(),
                user.getCreatedAt()
        );
    }
}
