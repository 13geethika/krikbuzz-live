package com.krikbuzz.live.modules.matches.dto;

import java.math.BigDecimal;
import java.util.List;

public record MatchResponse(
        String id,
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
        long lastDeliverySeq,
        List<InningsResponse> innings
) {
}
