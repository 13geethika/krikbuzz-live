package com.krikbuzz.live.controller;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.FanParticipant;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchInnings;
import com.krikbuzz.live.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.FanParticipantRepository;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchCommentaryRepository;
import com.krikbuzz.live.repository.MatchInningsRepository;
import com.krikbuzz.live.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.repository.MatchPredictionRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.service.DeliveryOutcome;
import com.krikbuzz.live.service.DemoMatchService;
import com.krikbuzz.live.service.MatchSimulationService;
import com.krikbuzz.live.service.LegacyDemoMatchStateRepairService;
import com.krikbuzz.live.service.PredictionResolutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FanPredictionApiIntegrationTest extends MatchIntegrationTestSupport {

    private static final String PARTICIPANT_ID = "local-phase6-user-01";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private BallDeliveryRepository ballDeliveryRepository;

    @Autowired
    private MatchCommentaryRepository commentaryRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private FanParticipantRepository participantRepository;

    @Autowired
    private MatchPredictionRepository predictionRepository;

    @Autowired
    private MatchLeaderboardRepository leaderboardRepository;

    @Autowired
    private MatchSimulationService simulationService;

    @Autowired
    private PredictionResolutionService resolutionService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {
        leaderboardRepository.deleteAll();
        predictionRepository.deleteAll();
        participantRepository.deleteAll();
        commentaryRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        inningsRepository.deleteAll();
        matchRepository.deleteAll();

        Match match = matchRepository.saveAndFlush(new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                2,
                2
        ));
        inningsRepository.saveAndFlush(new MatchInnings(
                match, 1, match.getTeam1(), match.getTeam2(), null
        ));
    }

    @Test
    void rejectsStaleWindowAndDuplicateSubmission() throws Exception {
        String firstSubmission = requestJson(PARTICIPANT_ID, 1, 0, 0, false);
        mockMvc.perform(get("/api/matches/demo/predictions/open")
                        .param("participantId", PARTICIPANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.innings").value(1))
                .andExpect(jsonPath("$.overNumber").value(0))
                .andExpect(jsonPath("$.closeCondition", containsString("over 1 begins")));

        simulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null)
        );

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstSubmission))
                .andExpect(status().isConflict());

        String nextOverSubmission = requestJson(PARTICIPANT_ID, 1, 1, 1, false);
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nextOverSubmission))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overNumber").value(1))
                .andExpect(jsonPath("$.resolved").value(false));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nextOverSubmission))
                .andExpect(status().isConflict());
    }

    @Test
    void awardsPointsOnceForAnExactOverPredictionAndReturnsResolvedResults() throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(PARTICIPANT_ID, 1, 0, 0, false)))
                .andExpect(status().isOk());

        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(ball == 0 ? 4 : 0, 0, ExtraType.NONE, false, null)
            );
        }

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", PARTICIPANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions[0].resolved").value(true))
                .andExpect(jsonPath("$.predictions[0].actualRuns").value(4))
                .andExpect(jsonPath("$.predictions[0].actualWicketInOver").value(false))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));

        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                resolutionService.resolveIfComplete("demo", 1, 1, 0, 6, false, true)
        );
        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(1))
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[0].points").value(10))
                .andExpect(jsonPath("$.entries[0].resolvedPredictions").value(1));
    }

    @Test
    void scoresRunBucketsAtTheirBoundariesAndAfterTheOverCompletes() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setOversLimit(3);
        matchRepository.saveAndFlush(match);
        submitBucket("local-bucket-zero", 0, 0);
        submitBucket("local-bucket-one", 0, 1);
        submitBucket("local-bucket-two", 0, 2);

        int[] firstOverRuns = {2, 2, 2, 2, 2, 1};
        for (int runs : firstOverRuns) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(runs, 0, ExtraType.NONE, false, null)
            );
        }

        submitBucket("local-zero-score", 1, 2);
        submitBucket("local-adjacent-score", 1, 1);
        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Oliver Bennett", "Arjun Nair",
                    new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
            );
        }
        submitBucket("local-zero-outside", 2, 2);
        submitBucket("local-exact-zero", 2, 0);
        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-bucket-zero"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions[0].actualRuns").value(11))
                .andExpect(jsonPath("$.predictions[0].actualRunBucket").value(2))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(0));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-bucket-one"))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(3));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-bucket-two"))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-zero-score"))
                .andExpect(jsonPath("$.predictions[0].actualRunBucket").value(1))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(3));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-adjacent-score"))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-zero-outside"))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(0));
        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", "local-exact-zero"))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));
    }

    @Test
    void resolvesPartialOverIncludingIllegalRunsWhenInningsEnds() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setWickets(9);
        matchRepository.saveAndFlush(match);
        MatchInnings innings = inningsRepository.findByMatch_IdAndInningsNumber("demo", 1).orElseThrow();
        innings.setWickets(9);
        inningsRepository.saveAndFlush(innings);

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(PARTICIPANT_ID, 1, 0, 0, true)))
                .andExpect(status().isOk());

        simulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 2, ExtraType.WIDE, false, null)
        );
        simulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.NO_BALL, false, null)
        );
        simulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 0, ExtraType.NONE, true, "BOWLED")
        );

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .param("participantId", PARTICIPANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions[0].resolved").value(true))
                .andExpect(jsonPath("$.predictions[0].actualRuns").value(3))
                .andExpect(jsonPath("$.predictions[0].actualWicketInOver").value(true))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));
        org.junit.jupiter.api.Assertions.assertEquals(2,
                matchRepository.findById("demo").orElseThrow().getCurrentInnings());
        org.junit.jupiter.api.Assertions.assertEquals(1, leaderboardRepository.count());
    }

    @Test
    void returnsLeaderboardInDeterministicRankOrder() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            saveLeaderboardEntry(match, "local-alpha", 15, true, true);
            saveLeaderboardEntry(match, "local-beta", 10, true, false);
            saveLeaderboardEntry(match, "local-beta", 5, true, false);
            saveLeaderboardEntry(match, "local-delta", 10, true, true);
            saveLeaderboardEntry(match, "local-delta", 5, true, false);
            saveLeaderboardEntry(match, "local-gamma", 10, true, true);
            saveLeaderboardEntry(match, "local-gamma", 5, true, false);
        });

        mockMvc.perform(get("/api/matches/demo/leaderboard").param("limit", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(4))
                .andExpect(jsonPath("$.entries[0].participantId").value("local-delta"))
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[0].points").value(15))
                .andExpect(jsonPath("$.entries[1].participantId").value("local-gamma"))
                .andExpect(jsonPath("$.entries[2].participantId").value("local-beta"))
                .andExpect(jsonPath("$.entries[3].participantId").value("local-alpha"));
    }

    @Test
    void handlesMissingMatchesAndInvalidPredictionRequests() throws Exception {
        mockMvc.perform(get("/api/matches/missing/predictions/open")
                        .param("participantId", PARTICIPANT_ID))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("not-a-local-participant", 1, 0, 10, true)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repairsLegacyMatchMetadataWithoutReplacingPersistedScores() {
        MatchRepository legacyMatchRepository = mock(MatchRepository.class);
        MatchInningsRepository legacyInningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                0,
                0
        );
        match.setCurrentInnings(0);
        match.setTotalRuns(83);
        match.setWickets(4);
        match.setLegalBalls(41);
        MatchInnings secondInnings = new MatchInnings(
                match, 2, match.getTeam2(), match.getTeam1(), 84
        );
        when(legacyMatchRepository.findById("demo")).thenReturn(java.util.Optional.of(match));
        when(legacyInningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo"))
                .thenReturn(java.util.List.of(secondInnings));
        when(legacyMatchRepository.save(any(Match.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LegacyDemoMatchStateRepairService repairService = new LegacyDemoMatchStateRepairService(
                legacyMatchRepository, legacyInningsRepository, DemoMatchService.DEMO_MATCH_ID
        );

        org.junit.jupiter.api.Assertions.assertTrue(repairService.repairDemoMatch());
        org.junit.jupiter.api.Assertions.assertEquals(20, match.getOversLimit());
        org.junit.jupiter.api.Assertions.assertEquals(2, match.getInningsLimit());
        org.junit.jupiter.api.Assertions.assertEquals(2, match.getCurrentInnings());
        org.junit.jupiter.api.Assertions.assertEquals(83, match.getTotalRuns());
        org.junit.jupiter.api.Assertions.assertEquals(4, match.getWickets());
        org.junit.jupiter.api.Assertions.assertEquals(41, match.getLegalBalls());
        verify(legacyMatchRepository).save(match);
    }

    @Test
    void doesNotModifyTheCurrentScoreWhenCreatingAMissingLegacyInningsSnapshot() {
        MatchRepository legacyMatchRepository = mock(MatchRepository.class);
        MatchInningsRepository legacyInningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE
        );
        match.setCurrentInnings(2);
        match.setTotalRuns(35);
        match.setWickets(1);
        match.setLegalBalls(18);
        when(legacyMatchRepository.findById("demo")).thenReturn(java.util.Optional.of(match));
        when(legacyInningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo"))
                .thenReturn(java.util.List.of());
        when(legacyInningsRepository.save(any(MatchInnings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LegacyDemoMatchStateRepairService repairService = new LegacyDemoMatchStateRepairService(
                legacyMatchRepository, legacyInningsRepository, DemoMatchService.DEMO_MATCH_ID
        );

        org.junit.jupiter.api.Assertions.assertTrue(repairService.repairDemoMatch());
        org.junit.jupiter.api.Assertions.assertEquals(35, match.getTotalRuns());
        org.junit.jupiter.api.Assertions.assertEquals(1, match.getWickets());
        org.junit.jupiter.api.Assertions.assertEquals(18, match.getLegalBalls());
        verify(legacyInningsRepository).save(any(MatchInnings.class));
        verify(legacyMatchRepository).save(match);
    }

    @Test
    void closesPredictionsForCompletedMatches() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setStatus(MatchStatus.COMPLETED);
        match.setResult("Match tied");
        matchRepository.saveAndFlush(match);

        mockMvc.perform(get("/api/matches/demo/predictions/open")
                        .param("participantId", PARTICIPANT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false))
                .andExpect(jsonPath("$.message", containsString("match is complete")));
    }

    @Test
    void acceptsRequiredNamedBucketContractAndRejectsInvalidBuckets() throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"11+\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictedRunBucket").value(2));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"unknown\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"0-5\",\"predictedRunBucket\":2}"))
                .andExpect(status().isBadRequest());
    }

    private String requestJson(
            String participantId,
            int innings,
            int overNumber,
            int predictedRunBucket,
            boolean wicketInOver
    ) {
        return "{\"participantId\":\"" + participantId
                + "\",\"innings\":" + innings
                + ",\"overNumber\":" + overNumber
                + ",\"predictedRunBucket\":" + predictedRunBucket
                + ",\"wicketInOver\":" + wicketInOver + "}";
    }

    private void submitBucket(String participantId, int overNumber, int bucket) throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(participantId, 1, overNumber, bucket, false)))
                .andExpect(status().isOk());
    }

    private void saveLeaderboardEntry(
            Match match,
            String participantId,
            int points,
            boolean correctRuns,
            boolean correctWicket
    ) {
        FanParticipant participant = participantRepository.findById(participantId)
                .orElseGet(() -> participantRepository.saveAndFlush(
                        new FanParticipant(participantId, "Local demo participant #" + participantId)
                ));
        MatchLeaderboardEntry entry = leaderboardRepository
                .findByMatch_IdAndParticipant_ParticipantId("demo", participantId)
                .orElseGet(() -> new MatchLeaderboardEntry(match, participant));
        entry.recordResolvedPrediction(points, correctRuns, correctWicket);
        leaderboardRepository.saveAndFlush(entry);
    }
}
