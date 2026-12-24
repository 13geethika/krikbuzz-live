package com.krikbuzz.live.modules.predictions.dto;

public record OpenPredictionResponse(
        boolean open,
        Integer innings,
        Integer overNumber,
        int legalBalls,
        int oversLimit,
        String closeCondition,
        String message,
        PredictionResponse submittedPrediction
) {
}
