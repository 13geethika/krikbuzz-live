package com.krikbuzz.live.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PredictionSubmissionRequest(
        @NotBlank
        @Size(max = 64)
        @Pattern(regexp = "local-[A-Za-z0-9_-]{1,58}")
        String participantId,
        @Min(1)
        int innings,
        @Min(0)
        int overNumber,
        @Min(0)
        @Max(2)
        int predictedRunBucket,
        boolean wicketInOver
) {
}
