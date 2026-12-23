package com.krikbuzz.live.dto;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
