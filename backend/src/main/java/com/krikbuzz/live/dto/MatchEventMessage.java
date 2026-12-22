package com.krikbuzz.live.dto;

public record MatchEventMessage(
        MatchEventType type,
        String matchId,
        long seq,
        BallResponse delivery,
        MatchScoreUpdate score,
        InningsResponse completedInnings,
        CommentaryResponse commentary,
        PredictionResponse prediction,
        DiscussionMessageResponse discussionMessage
) {
    public MatchEventMessage(
            MatchEventType type,
            String matchId,
            long seq,
            BallResponse delivery,
            MatchScoreUpdate score,
            InningsResponse completedInnings,
            CommentaryResponse commentary
    ) {
        this(type, matchId, seq, delivery, score, completedInnings, commentary, null, null);
    }

    public MatchEventMessage(
            MatchEventType type,
            String matchId,
            long seq,
            BallResponse delivery,
            MatchScoreUpdate score,
            InningsResponse completedInnings,
            CommentaryResponse commentary,
            PredictionResponse prediction
    ) {
        this(type, matchId, seq, delivery, score, completedInnings, commentary, prediction, null);
    }
}
