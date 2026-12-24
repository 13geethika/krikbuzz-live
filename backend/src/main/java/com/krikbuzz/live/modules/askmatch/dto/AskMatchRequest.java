package com.krikbuzz.live.modules.askmatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskMatchRequest(
        @NotBlank
        @Size(max = 500)
        String question
) {
}
