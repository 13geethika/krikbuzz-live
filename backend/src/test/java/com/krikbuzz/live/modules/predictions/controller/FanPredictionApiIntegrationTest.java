package com.krikbuzz.live.modules.predictions.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.predictions.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.predictions.repository.FanParticipantRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.matches.service.DeliveryOutcome;
import com.krikbuzz.live.modules.matches.service.DemoMatchService;
import com.krikbuzz.live.modules.matches.service.LegacyDemoMatchStateRepairService;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import com.krikbuzz.live.modules.predictions.service.PredictionResolutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private FanParticipantRepository participantRepository;

    @Autowired
    private MatchLeaderboardRepository leaderboardRepository;

    @Autowired
    private MatchSimulationService simulationService;

    @Autowired
    private PredictionResolutionService resolutionService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private String fanToken;

    @BeforeEach
    void setUp() throws Exception {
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
        fanToken = signupAndGetToken("pred-fan@example.com", "StrongPass123!", "Prediction Fan");
    }

    @Test
    void rejectsStaleWindowAndDuplicateSubmission() throws Exception {
        String firstSubmission = requestJson(1, 0, 0, false);
        mockMvc.perform(get("/api/matches/demo/predictions/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstSubmission))
                .andExpect(status().isConflict());

        String nextOverSubmission = requestJson(1, 1, 1, false);
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nextOverSubmission))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overNumber").value(1))
                .andExpect(jsonPath("$.resolved").value(false));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nextOverSubmission))
                .andExpect(status().isConflict());
    }

    @Test
    void awardsPointsOnceForAnExactOverPredictionAndReturnsResolvedResults() throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(1, 0, 0, false)))
                .andExpect(status().isOk());

        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(ball == 0 ? 4 : 0, 0, ExtraType.NONE, false, null)
            );
        }

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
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

        String zeroToken = signupAndGetToken("b0@example.com", "StrongPass123!", "Bucket Zero");
        String oneToken = signupAndGetToken("b1@example.com", "StrongPass123!", "Bucket One");
        String twoToken = signupAndGetToken("b2@example.com", "StrongPass123!", "Bucket Two");

        submitBucket(zeroToken, 0, 0);
        submitBucket(oneToken, 0, 1);
        submitBucket(twoToken, 0, 2);

        int[] firstOverRuns = {2, 2, 2, 2, 2, 1};
        for (int runs : firstOverRuns) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(runs, 0, ExtraType.NONE, false, null)
            );
        }

        submitBucket(zeroToken, 1, 2);
        submitBucket(oneToken, 1, 1);
        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Oliver Bennett", "Arjun Nair",
                    new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
            );
        }
        submitBucket(zeroToken, 2, 2);
        submitBucket(oneToken, 2, 0);
        for (int ball = 0; ball < 6; ball++) {
            simulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + zeroToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions[2].actualRuns").value(11))
                .andExpect(jsonPath("$.predictions[2].actualRunBucket").value(2))
                .andExpect(jsonPath("$.predictions[2].pointsAwarded").value(0))
                .andExpect(jsonPath("$.predictions[1].actualRunBucket").value(1))
                .andExpect(jsonPath("$.predictions[1].pointsAwarded").value(3))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(0));

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictions[2].pointsAwarded").value(3))
                .andExpect(jsonPath("$.predictions[1].pointsAwarded").value(10))
                .andExpect(jsonPath("$.predictions[0].pointsAwarded").value(10));

        mockMvc.perform(get("/api/matches/demo/predictions/results")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + twoToken))
                .andExpect(status().isOk())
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(1, 0, 0, true)))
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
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
    void handlesMissingMatchesAndAuthAndInvalidPredictionRequests() throws Exception {
        mockMvc.perform(get("/api/matches/missing/predictions/open"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"0-5\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/matches/demo/predictions/results"))
                .andExpect(status().isUnauthorized());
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

        mockMvc.perform(get("/api/matches/demo/predictions/open"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false))
                .andExpect(jsonPath("$.message", containsString("match is complete")));
    }

    @Test
    void acceptsRequiredNamedBucketContractAndRejectsInvalidBuckets() throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"11+\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictedRunBucket").value(2));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"unknown\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"0-5\",\"predictedRunBucket\":2}"))
                .andExpect(status().isBadRequest());
    }

    private String requestJson(int innings, int overNumber, int predictedRunBucket, boolean wicketInOver) {
        return "{\"innings\":" + innings
                + ",\"overNumber\":" + overNumber
                + ",\"predictedRunBucket\":" + predictedRunBucket
                + ",\"wicketInOver\":" + wicketInOver + "}";
    }

    private void submitBucket(String token, int overNumber, int bucket) throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(1, overNumber, bucket, false)))
                .andExpect(status().isOk());
    }

    private String signupAndGetToken(String email, String password, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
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
