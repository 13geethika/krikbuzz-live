package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;

public record CommentaryContext(
        String matchId,
        String matchName,
        CommentaryEventType eventType,
        long deliverySeq,
        int innings,
        int overNumber,
        int ballNumber,
        String battingTeam,
        String bowlingTeam,
        String batsman,
        String bowler,
        int runs,
        int extras,
        String extraType,
        int totalRuns,
        boolean wicket,
        String wicketType,
        int inningsRuns,
        int inningsWickets,
        int legalBalls,
        String overs,
        String status,
        String result
) {

    public String verifiedFacts() {
        return "Match: " + matchName
                + "; event: " + eventType
                + "; innings: " + innings
                + "; over and ball: " + overNumber + "." + ballNumber
                + "; batting team: " + battingTeam
                + "; bowling team: " + bowlingTeam
                + "; batter: " + batsman
                + "; bowler: " + bowler
                + "; runs off bat: " + runs
                + "; extras: " + extras + " (" + extraType + ")"
                + "; delivery total: " + totalRuns
                + "; wicket: " + wicket
                + (wicketType == null ? "" : " (" + wicketType + ")")
                + "; innings score: " + inningsRuns + "/" + inningsWickets
                + " after " + overs + " overs"
                + "; match status: " + status
                + (result == null ? "" : "; result: " + result);
    }
}
