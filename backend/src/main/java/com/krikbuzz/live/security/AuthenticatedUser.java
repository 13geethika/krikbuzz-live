package com.krikbuzz.live.security;

import com.krikbuzz.live.entity.UserRole;

public record AuthenticatedUser(
        Long id,
        String email,
        String name,
        UserRole role,
        String participantId
) {
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }
}
