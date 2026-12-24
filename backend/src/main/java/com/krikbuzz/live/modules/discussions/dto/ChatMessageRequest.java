package com.krikbuzz.live.modules.discussions.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
        @NotBlank
        @Size(max = 500)
        String text,
        @Size(max = 64)
        String participantId
) {
}
