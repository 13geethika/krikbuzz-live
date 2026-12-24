package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class DemoPlayerRotationServiceTest {

    private final DemoPlayerRotationService rotationService = new DemoPlayerRotationService();
    private final CricketScoringService scoringService = new CricketScoringService();

    @Test
    void rotatesStrikeForCompletedRunsAndOnOverCompletion() {
        Match match = createMatch();
        rotationService.initializeInnings(match);

        apply(match, delivery(match, 1, 0, ExtraType.NONE));
        assertEquals("Kabir Rao", match.getStriker());
        assertEquals("Aarav Mehta", match.getNonStriker());

        for (int ball = 0; ball < 5; ball++) {
            apply(match, delivery(match, 0, 0, ExtraType.NONE));
        }
        assertEquals(6, match.getLegalBalls());
        assertEquals("Aarav Mehta", match.getStriker());
    }

    @Test
    void keepsIllegalBallsInTheOverAndCountsByesAsLegal() {
        Match match = createMatch();
        rotationService.initializeInnings(match);

        apply(match, delivery(match, 0, 1, ExtraType.WIDE));
        apply(match, delivery(match, 0, 1, ExtraType.NO_BALL));
        assertEquals(0, match.getLegalBalls());
        assertEquals("Aarav Mehta", match.getStriker());

        apply(match, delivery(match, 0, 1, ExtraType.BYE));
        assertEquals(1, match.getLegalBalls());
        assertEquals("Kabir Rao", match.getStriker());
    }

    @Test
    void replacesDismissedBatterAndDoesNotRepeatBowlerInConsecutiveOvers() {
        Match match = createMatch();
        rotationService.initializeInnings(match);
        String firstBowler = match.getCurrentBowler();

        BallDelivery wicket = new BallDelivery(
                match, 1, 1, 0, 1, match.getStriker(), firstBowler,
                0, 0, ExtraType.NONE, true, "BOWLED"
        );
        scoringService.applyDelivery(match, wicket);
        rotationService.applyDelivery(match, wicket);
        assertEquals("Dev Malhotra", match.getStriker());

        for (int ball = 1; ball < 6; ball++) {
            BallDelivery legalDot = new BallDelivery(
                    match, ball + 1, 1, 0, ball + 1, match.getStriker(), firstBowler,
                    0, 0, ExtraType.NONE, false, null
            );
            scoringService.applyDelivery(match, legalDot);
            rotationService.applyDelivery(match, legalDot);
        }
        assertEquals(firstBowler, match.getPreviousBowler());
        rotationService.ensureCurrentBowler(match);
        assertNotEquals(firstBowler, match.getCurrentBowler());
    }

    private void apply(Match match, BallDelivery delivery) {
        scoringService.applyDelivery(match, delivery);
        rotationService.applyDelivery(match, delivery);
    }

    private BallDelivery delivery(Match match, int runs, int extras, ExtraType extraType) {
        return new BallDelivery(
                match, 1, 1, 0, 1, match.getStriker(), match.getCurrentBowler(),
                runs, extras, extraType, false, null
        );
    }

    private Match createMatch() {
        return new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        );
    }
}
