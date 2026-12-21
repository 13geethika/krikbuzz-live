package com.krikbuzz.live.dto;

public record BallResponse(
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
}
