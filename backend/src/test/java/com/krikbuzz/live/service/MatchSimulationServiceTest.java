package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.BallDelivery;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchSimulationServiceTest {

    @Test
    void sequencesEveryDeliveryAndRepeatsTheBallNumberAfterAnIllegalDelivery() {
        Match match = new Match("demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE);
        MatchRepository matchRepository = mock(MatchRepository.class);
        BallDeliveryRepository ballRepository = mock(BallDeliveryRepository.class);
        when(matchRepository.findById("demo")).thenReturn(Optional.of(match));
        when(ballRepository.findTopByMatch_IdOrderBySeqDesc("demo")).thenReturn(Optional.empty());
        when(ballRepository.save(any(BallDelivery.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        MatchSimulationService service = new MatchSimulationService(
                matchRepository, ballRepository, new CricketScoringService(), mock(DemoDeliveryGenerator.class));

        BallDelivery wide = service.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null)
        );
        when(ballRepository.findTopByMatch_IdOrderBySeqDesc("demo")).thenReturn(Optional.of(wide));
        BallDelivery legalBall = service.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
        );

        assertEquals(1, wide.getSeq());
        assertEquals(2, legalBall.getSeq());
        assertFalse(wide.isLegalDelivery());
        assertTrue(legalBall.isLegalDelivery());
        assertEquals(1, wide.getBallNumber());
        assertEquals(1, legalBall.getBallNumber());
        assertEquals(1, match.getLegalBalls());
        assertEquals(2, match.getTotalRuns());
        verify(ballRepository, org.mockito.Mockito.times(2)).save(any(BallDelivery.class));
        verify(matchRepository, org.mockito.Mockito.times(2)).save(match);
    }

    @Test
    void advancesOversAfterSixLegalDeliveries() {
        Match match = new Match("demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE);
        match.setLegalBalls(6);
        MatchRepository matchRepository = mock(MatchRepository.class);
        BallDeliveryRepository ballRepository = mock(BallDeliveryRepository.class);
        when(matchRepository.findById("demo")).thenReturn(Optional.of(match));
        when(ballRepository.findTopByMatch_IdOrderBySeqDesc("demo")).thenReturn(Optional.empty());
        when(ballRepository.save(any(BallDelivery.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        MatchSimulationService service = new MatchSimulationService(
                matchRepository, ballRepository, new CricketScoringService(), mock(DemoDeliveryGenerator.class));

        BallDelivery nextOver = service.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
        );

        assertEquals(1, nextOver.getOverNumber());
        assertEquals(1, nextOver.getBallNumber());
    }
}
