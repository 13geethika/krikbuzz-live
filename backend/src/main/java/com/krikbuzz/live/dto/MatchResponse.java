package com.krikbuzz.live.dto;

import java.math.BigDecimal;

public record MatchResponse(
        String id,
        String matchName,
        String team1,
        String team2,
        String status,
        int currentInnings,
        int totalRuns,
        int wickets,
        int legalBalls,
        String overs,
        BigDecimal runRate
) {
}
