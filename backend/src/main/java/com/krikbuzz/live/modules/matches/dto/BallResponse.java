package com.krikbuzz.live.modules.matches.dto;

public record BallResponse(
        long seq,
        int cycleNumber,
        int innings,
        int overNumber,
        int ballNumber,
        String batsman,
        String bowler,
        int runs,
        int extras,
        String extraType,
        int totalRuns,
        boolean wicket,
        String wicketType,
        boolean legalDelivery
) {
    public BallResponse(
            long seq,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            int runs,
            int extras,
            String extraType,
            int totalRuns,
            boolean wicket,
            String wicketType,
            boolean legalDelivery
    ) {
        this(seq, 1, innings, overNumber, ballNumber, batsman, bowler, runs, extras,
                extraType, totalRuns, wicket, wicketType, legalDelivery);
    }
}
