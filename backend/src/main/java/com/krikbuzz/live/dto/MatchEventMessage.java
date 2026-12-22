package com.krikbuzz.live.dto;

public record MatchEventMessage(
        MatchEventType type,
        String matchId,
        long seq,
        BallResponse delivery,
        MatchScoreUpdate score,
        InningsResponse completedInnings,
        CommentaryResponse commentary
) {
}
