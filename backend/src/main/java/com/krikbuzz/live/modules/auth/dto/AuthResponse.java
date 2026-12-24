package com.krikbuzz.live.modules.auth.dto;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
