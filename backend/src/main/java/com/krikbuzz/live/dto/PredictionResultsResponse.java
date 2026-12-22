package com.krikbuzz.live.dto;

import java.util.List;

public record PredictionResultsResponse(
        String matchId,
        String participantId,
        List<PredictionResponse> predictions
) {
}
