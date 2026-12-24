package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DemoPlayerRotationService {

    private static final List<String> HARBOR_BATTERS = List.of(
            "Aarav Mehta", "Kabir Rao", "Dev Malhotra", "Ishaan Kapoor",
            "Rohan Iyer", "Arjun Nair", "Vihaan Shah", "Kunal Desai",
            "Aditya Bose", "Yash Menon", "Neel Joshi"
    );
    private static final List<String> SUMMIT_BATTERS = List.of(
            "Oliver Bennett", "Noah Williams", "Ethan Clarke", "Liam Foster",
            "Jack Morgan", "Harry Cooper", "Leo Mitchell", "Mason Brooks",
            "Theo Parker", "Oscar Hughes", "Finn Campbell"
    );
    private static final List<String> HARBOR_BOWLERS = List.of(
            "Arjun Nair", "Vihaan Shah", "Kunal Desai", "Yash Menon", "Neel Joshi"
    );
    private static final List<String> SUMMIT_BOWLERS = List.of(
            "Jack Morgan", "Harry Cooper", "Leo Mitchell", "Oscar Hughes", "Finn Campbell"
    );

    public MatchInnings initializeInnings(Match match) {
        List<String> batters = battersFor(match);
        List<String> bowlers = bowlersFor(match);
        match.setStriker(batters.get(0));
        match.setNonStriker(batters.get(1));
        match.setNextBatterIndex(2);
        match.setCurrentBowler(bowlers.get(0));
        match.setPreviousBowler(null);
        match.setNextBowlerIndex(1);

        return new MatchInnings(
                match,
                match.getCurrentCycle(),
                match.getCurrentInnings(),
                battingTeam(match),
                bowlingTeam(match),
                match.getTargetRuns()
        );
    }

    public void ensureCurrentBowler(Match match) {
        if (match.getCurrentBowler() != null) {
            return;
        }

        List<String> bowlers = bowlersFor(match);
        int candidateIndex = match.getNextBowlerIndex();
        String candidate = bowlers.get(candidateIndex % bowlers.size());
        while (candidate.equals(match.getPreviousBowler())) {
            candidateIndex++;
            candidate = bowlers.get(candidateIndex % bowlers.size());
        }
        match.setCurrentBowler(candidate);
        match.setNextBowlerIndex((candidateIndex + 1) % bowlers.size());
    }

    public void applyDelivery(Match match, BallDelivery delivery) {
        if (delivery.isWicket()) {
            replaceStriker(match);
        } else if (runsCrossed(delivery) % 2 != 0) {
            swapStrike(match);
        }

        if (delivery.isLegalDelivery() && match.getLegalBalls() % 6 == 0) {
            swapStrike(match);
            match.setPreviousBowler(match.getCurrentBowler());
            match.setCurrentBowler(null);
        }
    }

    public String battingTeam(Match match) {
        return isTeam1Batting(match) ? match.getTeam1() : match.getTeam2();
    }

    public String bowlingTeam(Match match) {
        return isTeam1Batting(match) ? match.getTeam2() : match.getTeam1();
    }

    private void replaceStriker(Match match) {
        if (match.getWickets() >= 10) {
            return;
        }
        List<String> batters = battersFor(match);
        if (match.getNextBatterIndex() < batters.size()) {
            match.setStriker(batters.get(match.getNextBatterIndex()));
            match.setNextBatterIndex(match.getNextBatterIndex() + 1);
        }
    }

    private int runsCrossed(BallDelivery delivery) {
        return switch (delivery.getExtraType()) {
            case WIDE -> Math.max(0, delivery.getExtras() - 1);
            case BYE, LEG_BYE -> delivery.getExtras();
            case NO_BALL, NONE -> delivery.getRuns();
        };
    }

    private void swapStrike(Match match) {
        String previousStriker = match.getStriker();
        match.setStriker(match.getNonStriker());
        match.setNonStriker(previousStriker);
    }

    private List<String> battersFor(Match match) {
        return isTeam1Batting(match) ? HARBOR_BATTERS : SUMMIT_BATTERS;
    }

    private List<String> bowlersFor(Match match) {
        return isTeam1Batting(match) ? SUMMIT_BOWLERS : HARBOR_BOWLERS;
    }

    private boolean isTeam1Batting(Match match) {
        return match.getCurrentInnings() % 2 == 1;
    }
}
