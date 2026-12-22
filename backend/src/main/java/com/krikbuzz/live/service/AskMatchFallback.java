package com.krikbuzz.live.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class AskMatchFallback {

    public String answer(AskMatchContext context) {
        StringBuilder answer = new StringBuilder("Gemini is unavailable; here is the verified match data. ");
        answer.append(context.battingTeam())
                .append(" are ").append(context.totalRuns()).append("/")
                .append(context.wickets()).append(" after ").append(context.overs())
                .append(" overs, with a current run rate of ")
                .append(context.currentRunRate().toPlainString()).append(".");

        if (context.result() != null) {
            answer.append(" Result: ").append(context.result()).append(".");
        } else if (context.targetRuns() != null) {
            if (context.runsRequired() == 0) {
                answer.append(" The target of ").append(context.targetRuns()).append(" has been reached.");
            } else if (context.requiredRunRate() == null) {
                answer.append(" The target is ").append(context.targetRuns())
                        .append("; ").append(context.runsRequired())
                        .append(" runs remain, but no legal balls remain.");
            } else {
                answer.append(" The target is ").append(context.targetRuns())
                        .append("; ").append(context.runsRequired()).append(" runs are needed from ")
                        .append(context.ballsRemaining()).append(" balls (")
                        .append(context.oversRemaining()).append(" overs), requiring ")
                        .append(context.requiredRunRate().toPlainString())
                        .append(" runs per over. ")
                        .append(context.wicketsRemaining()).append(" wickets remain.");
            }
        } else {
            answer.append(" ").append(context.wicketsRemaining()).append(" wickets remain in this innings.");
        }

        List<String> recent = context.recentDeliveries().stream()
                .skip(Math.max(0, context.recentDeliveries().size() - 3L))
                .map(AskMatchContext.DeliveryFact::summary)
                .toList();
        if (!recent.isEmpty()) {
            answer.append(" Recent deliveries: ")
                    .append(recent.stream().collect(Collectors.joining("; ")))
                    .append(".");
        }
        return answer.toString();
    }
}
