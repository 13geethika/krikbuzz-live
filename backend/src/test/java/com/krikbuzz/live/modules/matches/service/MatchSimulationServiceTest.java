package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.predictions.service.PredictionResolutionService;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchPredictionRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.HashMap;
import java.util.Map;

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
        MatchInningsRepository inningsRepository = mockInningsRepository();
        when(matchRepository.findByIdForUpdate("demo")).thenReturn(Optional.of(match));
        when(ballRepository.save(any(BallDelivery.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        MatchSimulationService service = new MatchSimulationService(
                matchRepository,
                ballRepository,
                inningsRepository,
                new CricketScoringService(),
                new DemoDeliveryGenerator(),
                new DemoPlayerRotationService(),
                new MatchEventPublisher(event -> { }, new CricketScoringService()),
                predictionResolutionService(ballRepository),
                mock(DemoMatchService.class),
                DemoMatchService.DEMO_MATCH_ID
        );

        BallDelivery wide = service.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null)
        );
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
        verify(matchRepository, org.mockito.Mockito.times(4)).save(match);
    }

    @Test
    void advancesOversAfterSixLegalDeliveries() {
        Match match = new Match("demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE);
        match.setLegalBalls(6);
        MatchRepository matchRepository = mock(MatchRepository.class);
        BallDeliveryRepository ballRepository = mock(BallDeliveryRepository.class);
        MatchInningsRepository inningsRepository = mockInningsRepository();
        when(matchRepository.findByIdForUpdate("demo")).thenReturn(Optional.of(match));
        when(ballRepository.save(any(BallDelivery.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        MatchSimulationService service = new MatchSimulationService(
                matchRepository,
                ballRepository,
                inningsRepository,
                new CricketScoringService(),
                new DemoDeliveryGenerator(),
                new DemoPlayerRotationService(),
                new MatchEventPublisher(event -> { }, new CricketScoringService()),
                predictionResolutionService(ballRepository),
                mock(DemoMatchService.class),
                DemoMatchService.DEMO_MATCH_ID
        );

        BallDelivery nextOver = service.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
        );

        assertEquals(1, nextOver.getOverNumber());
        assertEquals(1, nextOver.getBallNumber());
    }

    private MatchInningsRepository mockInningsRepository() {
        MatchInningsRepository repository = mock(MatchInningsRepository.class);
        Map<String, MatchInnings> rows = new HashMap<>();
        when(repository.findByMatch_IdAndCycleNumberAndInningsNumber(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt()))
                .thenAnswer(invocation -> Optional.ofNullable(rows.get(
                        invocation.getArgument(0) + ":" + invocation.getArgument(1)
                                + ":" + invocation.getArgument(2)
                )));
        when(repository.save(any(MatchInnings.class))).thenAnswer(invocation -> {
            MatchInnings innings = invocation.getArgument(0);
            rows.put(innings.getMatch().getId() + ":" + innings.getCycleNumber()
                    + ":" + innings.getInningsNumber(), innings);
            return innings;
        });
        return repository;
    }

    private PredictionResolutionService predictionResolutionService(BallDeliveryRepository ballRepository) {
        when(ballRepository.findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt()
        )).thenReturn(java.util.List.of());
        return new PredictionResolutionService(
                ballRepository,
                mock(MatchPredictionRepository.class),
                mock(MatchLeaderboardRepository.class),
                new MatchEventPublisher(event -> { }, new CricketScoringService())
        );
    }
}
