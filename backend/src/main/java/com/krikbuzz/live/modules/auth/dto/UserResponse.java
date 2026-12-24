package com.krikbuzz.live.modules.auth.dto;

import com.krikbuzz.live.modules.auth.entity.UserRole;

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
