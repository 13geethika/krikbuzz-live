package com.krikbuzz.live.modules.matches.dto;

import java.math.BigDecimal;

public record MatchScoreUpdate(
        String matchName,
        String team1,
        String team2,
        String status,
        int currentInnings,
        int currentCycle,
        int totalRuns,
        int wickets,
        int legalBalls,
        String overs,
        BigDecimal runRate,
        int oversLimit,
        Integer targetRuns,
        String result,
        long lastDeliverySeq
) {
}
