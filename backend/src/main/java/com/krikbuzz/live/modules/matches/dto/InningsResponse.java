package com.krikbuzz.live.modules.matches.dto;

public record InningsResponse(
        int cycleNumber,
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
    public InningsResponse(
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
        this(1, innings, battingTeam, bowlingTeam, runs, wickets, legalBalls, overs,
                targetRuns, completed, result);
    }
}
