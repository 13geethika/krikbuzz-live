package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DiscussionMessageRequest(
        @Size(max = 64)
        String participantId,
        @NotBlank
        @Size(max = 500)
        String content
) {
}
