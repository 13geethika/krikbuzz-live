package com.krikbuzz.live.modules.askmatch.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record AskMatchContext(
        String matchName,
        String status,
        String result,
        int cycleNumber,
        int currentInnings,
        String battingTeam,
        String bowlingTeam,
        int totalRuns,
        int wickets,
        int wicketsRemaining,
        int legalBalls,
        String overs,
        int oversLimit,
        BigDecimal currentRunRate,
        Integer targetRuns,
        Integer runsRequired,
        int ballsRemaining,
        String oversRemaining,
        BigDecimal requiredRunRate,
        List<InningsFact> innings,
        List<DeliveryFact> recentDeliveries,
        List<BatterScoreFact> batterScores
) {

    public AskMatchContext(
            String matchName,
            String status,
            String result,
            int currentInnings,
            String battingTeam,
            String bowlingTeam,
            int totalRuns,
            int wickets,
            int wicketsRemaining,
            int legalBalls,
            String overs,
            int oversLimit,
            BigDecimal currentRunRate,
            Integer targetRuns,
            Integer runsRequired,
            int ballsRemaining,
            String oversRemaining,
            BigDecimal requiredRunRate,
            List<InningsFact> innings,
            List<DeliveryFact> recentDeliveries
    ) {
        this(
                matchName, status, result, 1, currentInnings, battingTeam, bowlingTeam,
                totalRuns, wickets, wicketsRemaining, legalBalls, overs, oversLimit,
                currentRunRate, targetRuns, runsRequired, ballsRemaining, oversRemaining,
                requiredRunRate, innings, recentDeliveries, List.of()
        );
    }

    public String verifiedFacts() {
        StringBuilder facts = new StringBuilder()
                .append("Match: ").append(matchName)
                .append("; status: ").append(status)
                .append("; result: ").append(result == null ? "not decided" : result)
                .append("; cycle: ").append(cycleNumber)
                .append("; current innings: ").append(currentInnings)
                .append("; batting team: ").append(battingTeam)
                .append("; bowling team: ").append(bowlingTeam)
                .append("; current score: ").append(totalRuns).append("/").append(wickets)
                .append("; wickets remaining: ").append(wicketsRemaining)
                .append("; legal balls: ").append(legalBalls)
                .append("; overs: ").append(overs).append(" of ").append(oversLimit)
                .append("; current run rate: ").append(currentRunRate.toPlainString())
                .append("; balls per over: 6");

        if (targetRuns != null) {
            facts.append("; target: ").append(targetRuns)
                    .append("; runs required: ").append(runsRequired)
                    .append("; balls remaining: ").append(ballsRemaining)
                    .append("; overs remaining: ").append(oversRemaining)
                    .append("; required run rate: ")
                    .append(requiredRunRate == null
                            ? "not calculable"
                            : requiredRunRate.toPlainString());
        }
        for (InningsFact inningsFact : innings) {
            facts.append("\nInnings ").append(inningsFact.innings())
                    .append(": ").append(inningsFact.battingTeam())
                    .append(" ").append(inningsFact.runs()).append("/")
                    .append(inningsFact.wickets()).append(" in ")
                    .append(inningsFact.overs()).append(" overs")
                    .append(inningsFact.completed() ? ", completed" : ", in progress");
            if (inningsFact.result() != null) {
                facts.append(", result: ").append(inningsFact.result());
            }
        }
        Map<Integer, List<BatterScoreFact>> byInnings = batterScores.stream()
                .collect(Collectors.groupingBy(BatterScoreFact::innings, TreeMap::new, Collectors.toList()));
        for (Map.Entry<Integer, List<BatterScoreFact>> entry : byInnings.entrySet()) {
            String leaders = entry.getValue().stream()
                    .map(score -> score.batsman() + " " + score.batRuns())
                    .collect(Collectors.joining(", "));
            facts.append("\nBatter runs off the bat (extras excluded), cycle ")
                    .append(cycleNumber)
                    .append(", innings ").append(entry.getKey())
                    .append(": ").append(leaders);
        }
        for (DeliveryFact delivery : recentDeliveries) {
            facts.append("\nDelivery in innings ").append(delivery.innings())
                    .append(" at ").append(delivery.overNumber()).append(".")
                    .append(delivery.ballNumber()).append(": ")
                    .append(delivery.batsman()).append(" vs ").append(delivery.bowler())
                    .append(", bat runs ").append(delivery.runs())
                    .append(", extras ").append(delivery.extras())
                    .append(", total ").append(delivery.totalRuns())
                    .append(", wicket ").append(delivery.wicket())
                    .append("; summary: ").append(delivery.summary());
        }
        return facts.toString();
    }

    public record InningsFact(
            int innings,
            String battingTeam,
            int runs,
            int wickets,
            String overs,
            boolean completed,
            String result
    ) {
    }

    public record BatterScoreFact(
            int innings,
            String batsman,
            long batRuns
    ) {
    }

    public record DeliveryFact(
            long seq,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            int runs,
            int extras,
            int totalRuns,
            boolean wicket
    ) {
        public String summary() {
            String deliveryDescription = wicket
                    ? "wicket"
                    : totalRuns + " run" + (totalRuns == 1 ? "" : "s");
            String context = "Innings " + innings + ", " + overNumber + "." + ballNumber
                    + ": " + deliveryDescription;
            return context + " (" + batsman + " vs " + bowler + ")";
        }
    }
}
