package com.krikbuzz.live.modules.askmatch.service;

import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
public class AskMatchFallback {

    public String answer(AskMatchContext context, String question) {
        String normalized = question.toLowerCase(Locale.ROOT);
        String unavailable = unavailableStatisticAnswer(normalized);
        if (unavailable != null) {
            return unavailable;
        }
        if (asksForTopScorer(normalized)) {
            return topScorerAnswer(context, normalized);
        }
        if (containsAny(normalized, "required run rate", "required rate", "run rate", "runs required")) {
            return requiredRunRateAnswer(context);
        }
        if (normalized.contains("wicket") && asksForWicketPrediction(normalized)) {
            return "Persisted match data shows past wickets only; it cannot predict whether a wicket will fall.";
        }
        if (normalized.contains("wicket")
                && containsAny(normalized, "fallen", "lost", "out so far")) {
            return context.wickets() + " wickets have fallen. " + currentScore(context) + ".";
        }
        if (containsAny(normalized, "wicket", "how many are out")) {
            return context.wicketsRemaining() + " wickets remain. "
                    + currentScore(context) + ".";
        }
        if (containsAny(normalized, "recent", "last over", "last ball", "latest delivery")) {
            return recentDeliveriesAnswer(context);
        }
        if (containsAny(normalized, "result", "who won", "winner")) {
            return context.result() == null
                    ? "The match is still in progress, so no result is recorded."
                    : "Match result: " + context.result() + ".";
        }
        if (containsAny(normalized, "over", "overs", "balls remaining")) {
            return context.battingTeam() + " have faced " + context.overs()
                    + " overs out of " + context.oversLimit() + " in this innings. "
                    + currentScore(context) + ".";
        }
        if (containsAny(normalized, "run", "score", "situation", "summarize", "summary")) {
            return matchSituation(context);
        }
        return "I can answer from persisted match data about the score, top scorer (runs off the bat), "
                + "run rates, wickets, overs, recent deliveries, or the match result.";
    }

    public String unavailableStatisticAnswer(String question) {
        String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT);
        String statistic = null;
        if (containsAny(normalized, "venue", "stadium", "ground", "pitch report", "weather", "umpire", "toss")) {
            statistic = "match metadata such as venue, weather, pitch report, toss, or umpires";
        } else if (containsAny(normalized, "who will win", "who is going to win", "predict the winner")) {
            statistic = "future match outcome predictions";
        } else if (containsAny(normalized, "partnership", "strike rate", "economy rate",
                "player statistics", "player stats", "batting figures", "bowling figures",
                "how many fours", "how many sixes", "boundary count", "powerplay score",
                "balls faced", "wickets taken by")) {
            statistic = "detailed player and phase statistics";
        }
        return statistic == null
                ? null
                : "This match feed does not store " + statistic + ", so that statistic is unavailable.";
    }

    private boolean asksForTopScorer(String normalized) {
        return containsAny(normalized,
                "top scorer", "leading scorer", "highest scorer", "top run scorer",
                "most runs", "who scored the most", "who has scored the most");
    }

    private String topScorerAnswer(AskMatchContext context, String normalized) {
        if (context.batterScores() == null || context.batterScores().isEmpty()) {
            return "No deliveries have been recorded yet in cycle " + context.cycleNumber()
                    + ", so there is no top scorer yet.";
        }

        Integer requestedInnings = parseRequestedInnings(normalized);
        boolean overallCycle = requestedInnings == null
                && containsAny(normalized, "overall", "match", "both innings", "so far in the game");

        if (overallCycle) {
            return formatLeaders(
                    context.batterScores(),
                    "cycle " + context.cycleNumber() + " (across recorded innings)",
                    true
            );
        }

        int targetInnings = requestedInnings != null ? requestedInnings : context.currentInnings();
        List<AskMatchContext.BatterScoreFact> scoped = context.batterScores().stream()
                .filter(score -> score.innings() == targetInnings)
                .toList();
        if (scoped.isEmpty()) {
            return "No deliveries have been recorded yet for innings " + targetInnings
                    + " in cycle " + context.cycleNumber() + ", so there is no top scorer yet.";
        }
        return formatLeaders(
                scoped,
                "innings " + targetInnings + " (cycle " + context.cycleNumber() + ")",
                false
        );
    }

    private String formatLeaders(
            List<AskMatchContext.BatterScoreFact> scores,
            String scopeLabel,
            boolean includeInnings
    ) {
        long highestRuns = scores.stream()
                .mapToLong(AskMatchContext.BatterScoreFact::batRuns)
                .max()
                .orElse(0);
        if (highestRuns <= 0) {
            return "No runs off the bat have been scored yet in " + scopeLabel
                    + " (extras are excluded from batter totals).";
        }
        List<AskMatchContext.BatterScoreFact> leaders = scores.stream()
                .filter(score -> score.batRuns() == highestRuns)
                .sorted(Comparator.comparingInt(AskMatchContext.BatterScoreFact::innings)
                        .thenComparing(AskMatchContext.BatterScoreFact::batsman))
                .toList();
        String runWord = highestRuns == 1 ? "run" : "runs";
        if (leaders.size() == 1) {
            AskMatchContext.BatterScoreFact leader = leaders.get(0);
            String inningsSuffix = includeInnings ? " (innings " + leader.innings() + ")" : "";
            return "The top scorer in " + scopeLabel + " is " + leader.batsman()
                    + inningsSuffix + " with " + highestRuns + " " + runWord
                    + " off the bat (extras excluded).";
        }
        String names = leaders.stream()
                .map(score -> includeInnings
                        ? score.batsman() + " (innings " + score.innings() + ")"
                        : score.batsman())
                .collect(Collectors.joining(" and "));
        return "There is a tie for top scorer in " + scopeLabel + ": " + names
                + " with " + highestRuns + " " + runWord + " each off the bat (extras excluded).";
    }

    private Integer parseRequestedInnings(String normalized) {
        if (containsAny(normalized, "innings 1", "1st innings", "first innings")) {
            return 1;
        }
        if (containsAny(normalized, "innings 2", "2nd innings", "second innings")) {
            return 2;
        }
        return null;
    }

    private String requiredRunRateAnswer(AskMatchContext context) {
        if (context.targetRuns() == null) {
            return "There is no chase underway, so a required run rate is not available. "
                    + "The current run rate is " + context.currentRunRate().toPlainString()
                    + " runs per over.";
        }
        if (context.runsRequired() == 0) {
            return "The target of " + context.targetRuns()
                    + " has been reached; no further runs are required.";
        }
        if (context.requiredRunRate() == null) {
            return context.runsRequired() + " runs are required, but no legal balls remain.";
        }
        return currentScore(context) + ". " + context.runsRequired() + " runs are needed from " + context.ballsRemaining()
                + " balls (" + context.oversRemaining() + " overs), requiring "
                + context.requiredRunRate().toPlainString() + " runs per over.";
    }

    private String recentDeliveriesAnswer(AskMatchContext context) {
        List<String> recent = context.recentDeliveries().stream()
                .skip(Math.max(0, context.recentDeliveries().size() - 3L))
                .map(AskMatchContext.DeliveryFact::summary)
                .toList();
        return recent.isEmpty()
                ? "No deliveries have been recorded yet."
                : "Recent deliveries: " + recent.stream().collect(Collectors.joining("; ")) + ".";
    }

    private String matchSituation(AskMatchContext context) {
        String situation = currentScore(context) + "; "
                + context.wicketsRemaining() + " wickets remain and the current run rate is "
                + context.currentRunRate().toPlainString() + " runs per over.";
        if (context.result() != null) {
            return situation + " Match result: " + context.result() + ".";
        }
        if (context.targetRuns() != null && context.runsRequired() != null) {
            if (context.runsRequired() == 0) {
                return situation + " The target has been reached.";
            }
            return situation + " " + context.runsRequired() + " runs are needed from "
                    + context.ballsRemaining() + " balls; the required run rate is "
                    + (context.requiredRunRate() == null
                    ? "not calculable"
                    : context.requiredRunRate().toPlainString()) + ".";
        }
        return situation;
    }

    private String currentScore(AskMatchContext context) {
        return context.battingTeam() + " are " + context.totalRuns() + "/"
                + context.wickets() + " after " + context.overs() + " overs";
    }

    private boolean containsAny(String question, String... phrases) {
        for (String phrase : phrases) {
            if (question.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    private boolean asksForWicketPrediction(String question) {
        return containsAny(question, "predict", "chance", "likely")
                || question.matches(".*\\b(will|would|can|could|might|may)\\b.*\\bwicket\\b.*");
    }
}
