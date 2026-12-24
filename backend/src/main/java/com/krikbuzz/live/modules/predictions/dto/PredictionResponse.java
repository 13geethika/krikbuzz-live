package com.krikbuzz.live.modules.predictions.dto;

import java.time.Instant;

public record PredictionResponse(
        long id,
        String matchId,
        String participantId,
        String participantName,
        int cycleNumber,
        int innings,
        int overNumber,
        int predictedRunBucket,
        boolean wicketInOver,
        Integer actualRuns,
        Integer actualRunBucket,
        Boolean actualWicketInOver,
        int pointsAwarded,
        boolean resolved,
        Instant createdAt,
        Instant resolvedAt
) {
}
