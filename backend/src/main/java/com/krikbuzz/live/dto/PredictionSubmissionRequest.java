package com.krikbuzz.live.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PredictionSubmissionRequest(
        @Size(max = 64)
        @Pattern(regexp = "local-[A-Za-z0-9_-]{1,58}")
        String participantId,
        @NotNull @Min(1)
        Integer innings,
        @JsonAlias("over") @NotNull @Min(0)
        Integer overNumber,
        @Min(0) @Max(2)
        Integer predictedRunBucket,
        boolean wicketInOver,
        @Pattern(regexp = "0-5|6-10|11\\+")
        String bucket
) {
    @AssertTrue(message = "Provide a valid run bucket")
    public boolean isBucketConsistent() {
        Integer named = namedBucket();
        return (bucket == null || named != null)
                && (predictedRunBucket != null || named != null)
                && (predictedRunBucket == null || named == null || predictedRunBucket.equals(named));
    }

    public int resolvedRunBucket() {
        return predictedRunBucket != null ? predictedRunBucket : namedBucket();
    }

    private Integer namedBucket() {
        if (bucket == null) {
            return null;
        }
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> null;
        };
    }
}
