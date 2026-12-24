package com.krikbuzz.live.modules.predictions.dto;

import java.util.List;

public record PredictionResultsResponse(
        String matchId,
        String participantId,
        List<PredictionResponse> predictions
) {
}
