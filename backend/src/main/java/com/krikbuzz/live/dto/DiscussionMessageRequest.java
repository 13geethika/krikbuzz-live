package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DiscussionMessageRequest(
        @NotBlank
        @Size(max = 64)
        @Pattern(regexp = "local-[A-Za-z0-9_-]{1,58}")
        String participantId,
        @NotBlank
        @Size(max = 500)
        String content
) {
}
