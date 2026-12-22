package com.krikbuzz.live.service;

import org.springframework.stereotype.Component;

@Component
public class DeterministicCommentaryFallback {

    public String generate(CommentaryContext context) {
        return switch (context.eventType()) {
            case BOUNDARY -> context.batsman() + " scores " + context.runs()
                    + " off the bat for " + context.battingTeam() + "; the innings is "
                    + score(context) + " after " + context.overs() + " overs.";
            case WICKET -> context.batsman() + " is out"
                    + (context.wicketType() == null ? "" : " (" + context.wicketType() + ")")
                    + "; " + context.battingTeam() + " are " + score(context)
                    + " after " + context.overs() + " overs.";
            case INNINGS_COMPLETED -> context.battingTeam() + completeVerb(context)
                    + " the innings at " + score(context) + " after " + context.overs() + " overs.";
            case MATCH_COMPLETED -> (context.result() == null
                    ? "The match is complete."
                    : context.result() + ".") + " " + context.battingTeam()
                    + " finish on " + score(context) + " after " + context.overs() + " overs.";
        };
    }

    private String score(CommentaryContext context) {
        return context.inningsRuns() + "/" + context.inningsWickets();
    }

    private String completeVerb(CommentaryContext context) {
        return context.battingTeam().endsWith("s") ? " complete" : " completes";
    }
}
