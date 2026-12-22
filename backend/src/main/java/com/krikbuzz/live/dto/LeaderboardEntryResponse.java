package com.krikbuzz.live.dto;

public record LeaderboardEntryResponse(
        int rank,
        String participantId,
        String participantName,
        int points,
        int resolvedPredictions,
        int correctRunPredictions,
        int correctWicketPredictions
) {
}
