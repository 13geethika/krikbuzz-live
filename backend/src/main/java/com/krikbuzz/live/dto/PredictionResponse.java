package com.krikbuzz.live.dto;

import java.time.Instant;

public record PredictionResponse(
        long id,
        String matchId,
        String participantId,
        String participantName,
        int innings,
        int overNumber,
        int predictedRuns,
        boolean wicketInOver,
        Integer actualRuns,
        Boolean actualWicketInOver,
        int pointsAwarded,
        boolean resolved,
        Instant createdAt,
        Instant resolvedAt
) {
}
