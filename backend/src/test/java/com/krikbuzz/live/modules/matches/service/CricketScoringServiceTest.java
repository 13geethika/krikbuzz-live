package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CricketScoringServiceTest {

    private CricketScoringService scoringService;
    private Match match;

    @BeforeEach
    void setUp() {
        scoringService = new CricketScoringService();
        match = new Match("demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE);
    }

    @Test
    void addsRunsAndExtrasToTheScore() {
        scoringService.applyDelivery(match, delivery(1, 2, 1, ExtraType.BYE, false));

        assertEquals(3, match.getTotalRuns());
        assertEquals(1, match.getLegalBalls());
    }

    @Test
    void widesAndNoBallsAddRunsWithoutConsumingLegalBalls() {
        scoringService.applyDelivery(match, delivery(1, 0, 1, ExtraType.WIDE, false));
        scoringService.applyDelivery(match, delivery(2, 1, 1, ExtraType.NO_BALL, false));

        assertEquals(3, match.getTotalRuns());
        assertEquals(0, match.getLegalBalls());
    }

    @Test
    void byesAndLegByesAreLegalDeliveries() {
        scoringService.applyDelivery(match, delivery(1, 0, 2, ExtraType.BYE, false));
        scoringService.applyDelivery(match, delivery(2, 0, 1, ExtraType.LEG_BYE, false));

        assertEquals(2, match.getLegalBalls());
        assertEquals(3, match.getTotalRuns());
    }

    @Test
    void formatsOversFromWholeLegalBallCounts() {
        assertEquals("0.0", scoringService.formatOvers(0));
        assertEquals("0.3", scoringService.formatOvers(3));
        assertEquals("1.0", scoringService.formatOvers(6));
        assertEquals("2.2", scoringService.formatOvers(14));
        assertThrows(IllegalArgumentException.class, () -> scoringService.formatOvers(-1));
    }

    @Test
    void incrementsWicketsOnlyForRecordedWickets() {
        scoringService.applyDelivery(match, delivery(1, 0, 0, ExtraType.NONE, false));
        scoringService.applyDelivery(match, delivery(2, 0, 0, ExtraType.NONE, true));

        assertEquals(1, match.getWickets());
        assertEquals(2, match.getLegalBalls());
    }

    @Test
    void calculatesRunRateWithoutDividingByZero() {
        assertEquals(new BigDecimal("0.00"), scoringService.calculateRunRate(0, 0));
        assertEquals(new BigDecimal("30.00"), scoringService.calculateRunRate(15, 3));
        assertEquals(new BigDecimal("6.43"), scoringService.calculateRunRate(15, 14));
    }

    @Test
    void onlyWideAndNoBallAreIllegalExtraTypes() {
        assertFalse(scoringService.isLegalDelivery(ExtraType.WIDE));
        assertFalse(scoringService.isLegalDelivery(ExtraType.NO_BALL));
        assertTrue(scoringService.isLegalDelivery(ExtraType.BYE));
        assertTrue(scoringService.isLegalDelivery(ExtraType.LEG_BYE));
        assertTrue(scoringService.isLegalDelivery(ExtraType.NONE));
    }

    private BallDelivery delivery(
            long sequence,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket
    ) {
        return new BallDelivery(
                match,
                sequence,
                1,
                0,
                (int) sequence,
                "Aarav Mehta",
                "Jack Morgan",
                runs,
                extras,
                extraType,
                wicket,
                wicket ? "BOWLED" : null
        );
    }
}
