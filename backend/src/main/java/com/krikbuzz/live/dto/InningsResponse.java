package com.krikbuzz.live.dto;

public record InningsResponse(
        int innings,
        String battingTeam,
        String bowlingTeam,
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        Integer targetRuns,
        boolean completed,
        String result
) {
}
