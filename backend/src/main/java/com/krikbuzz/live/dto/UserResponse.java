package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.UserRole;

import java.time.Instant;

public record UserResponse(
        Long id,
        String email,
        String name,
        UserRole role,
        String participantId,
        Instant createdAt
) {
}
