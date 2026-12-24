package com.krikbuzz.live.modules.auth.security;

import com.krikbuzz.live.modules.auth.entity.UserRole;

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
