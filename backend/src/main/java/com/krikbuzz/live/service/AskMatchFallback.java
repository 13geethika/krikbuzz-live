package com.krikbuzz.live.service;

import org.springframework.stereotype.Component;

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
        return "I can answer from persisted match data about the score, run rates, wickets, overs, "
                + "recent deliveries, or the match result.";
    }

    public String unavailableStatisticAnswer(String question) {
        String statistic = null;
        if (containsAny(question, "venue", "stadium", "ground")) {
            statistic = "the venue";
        } else if (containsAny(question, "partnership", "strike rate", "economy rate",
                "top scorer", "leading scorer", "player statistics", "player stats",
                "batting figures", "bowling figures", "how many fours", "how many sixes",
                "boundary count", "powerplay score", "who scored", "most runs",
                "runs by", "player's runs", "player runs")) {
            statistic = "player and innings statistics";
        }
        return statistic == null
                ? null
                : "This match feed does not store " + statistic + ", so that statistic is unavailable.";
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
