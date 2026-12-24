package com.krikbuzz.live.config;

import com.krikbuzz.live.modules.predictions.dto.OpenPredictionResponse;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.exception.MatchSimulationConflictException;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.predictions.service.FanPredictionService;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.seed.sample-matches.enabled=true")
class SampleMatchesInitializerTest {

    @Autowired
    private SampleMatchesInitializer initializer;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private BallDeliveryRepository deliveryRepository;

    @Autowired
    private FanPredictionService predictionService;

    @Autowired
    private MatchSimulationService simulationService;

    @Test
    void seedsTwoCompletedAndTwoUpcomingMatchesIdempotentlyWithoutAlteringDemo() {
        Match demoBefore = matchRepository.findById("demo").orElseThrow();
        long completedCount = matchRepository.findAll().stream()
                .filter(match -> match.getId().startsWith("match-completed-")
                        && match.getStatus() == MatchStatus.COMPLETED)
                .count();
        long upcomingCount = matchRepository.findAll().stream()
                .filter(match -> match.getId().startsWith("match-upcoming-")
                        && match.getStatus() == MatchStatus.UPCOMING)
                .count();

        assertEquals(2, completedCount);
        assertEquals(2, upcomingCount);

        assertEquals(2, inningsRepository
                .findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(
                        SampleMatchesInitializer.COMPLETED_MATCH_1_ID)
                .size());
        assertEquals(12, deliveryRepository
                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                        SampleMatchesInitializer.COMPLETED_MATCH_1_ID, 0L, Pageable.unpaged())
                .size());
        assertEquals(2, inningsRepository
                .findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(
                        SampleMatchesInitializer.COMPLETED_MATCH_2_ID)
                .size());
        assertEquals(9, deliveryRepository
                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                        SampleMatchesInitializer.COMPLETED_MATCH_2_ID, 0L, Pageable.unpaged())
                .size());

        assertEquals(0, initializer.seedSampleMatches());

        Match demoAfter = matchRepository.findById("demo").orElseThrow();
        assertEquals(demoBefore.getStatus(), demoAfter.getStatus());
        assertEquals(demoBefore.getTotalRuns(), demoAfter.getTotalRuns());
        assertEquals(demoBefore.getLastDeliverySeq(), demoAfter.getLastDeliverySeq());

        OpenPredictionResponse upcomingWindow = predictionService.getOpenPrediction(
                SampleMatchesInitializer.UPCOMING_MATCH_1_ID, null
        );
        assertFalse(upcomingWindow.open());
        assertEquals("Predictions open when the match starts.", upcomingWindow.message());

        assertThrows(
                MatchSimulationConflictException.class,
                () -> simulationService.simulateNextDelivery(SampleMatchesInitializer.UPCOMING_MATCH_1_ID)
        );
        assertThrows(
                MatchSimulationConflictException.class,
                () -> simulationService.simulateNextDelivery(SampleMatchesInitializer.COMPLETED_MATCH_1_ID)
        );
    }
}
