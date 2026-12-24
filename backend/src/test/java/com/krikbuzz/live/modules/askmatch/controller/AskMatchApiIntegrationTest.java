package com.krikbuzz.live.modules.askmatch.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AskMatchApiIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private BallDeliveryRepository deliveryRepository;

    private String fanToken;

    @BeforeEach
    void setUp() throws Exception {
        Match match = new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        );
        match.setCurrentInnings(2);
        match.setTotalRuns(75);
        match.setWickets(3);
        match.setLegalBalls(60);
        match.setTargetRuns(151);
        match.setLastDeliverySeq(63);
        matchRepository.saveAndFlush(match);

        MatchInnings firstInnings = new MatchInnings(
                match, 1, "Harbor Hawks", "Summit Strikers", null
        );
        firstInnings.setTotalRuns(150);
        firstInnings.setWickets(8);
        firstInnings.setLegalBalls(120);
        firstInnings.setCompleted(true);
        inningsRepository.save(firstInnings);

        MatchInnings secondInnings = new MatchInnings(
                match, 2, "Summit Strikers", "Harbor Hawks", 151
        );
        secondInnings.setTotalRuns(75);
        secondInnings.setWickets(3);
        secondInnings.setLegalBalls(60);
        inningsRepository.saveAndFlush(secondInnings);

        for (int seq = 61; seq <= 63; seq++) {
            BallDelivery delivery = new BallDelivery(
                    match, seq, 2, 10, seq - 60,
                    "Oliver Bennett", "Arjun Nair",
                    seq == 63 ? 4 : 1, 0, ExtraType.NONE, false, null
            );
            delivery.setTotalRuns(seq == 63 ? 4 : 1);
            delivery.setLegalDelivery(true);
            deliveryRepository.save(delivery);
        }
        deliveryRepository.flush();

        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ask-fan@example.com\",\"password\":\"StrongPass123!\",\"name\":\"Ask Fan\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        fanToken = objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    @Test
    void answersRequiredRunRateFromPersistedScoreWhenGeminiIsDisabled() throws Exception {
        mockMvc.perform(post("/api/matches/demo/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the required run rate?\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the required run rate?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("75/3")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("7.60")));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What happened in the recent deliveries?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("10.3: 4 runs")));
    }

    @Test
    void calculatesTopScorerFromBatRunsExcludingExtrasAndScopedToCurrentCycle() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setCurrentCycle(2);
        matchRepository.saveAndFlush(match);

        // Previous cycle (cycle 1) big score must NOT leak into cycle 2.
        BallDelivery oldCycle = new BallDelivery(
                match, 1, 1, 2, 0, 1, "Ghost Batter", "Arjun Nair",
                6, 0, ExtraType.NONE, false, null
        );
        oldCycle.setTotalRuns(6);
        oldCycle.setLegalDelivery(true);
        deliveryRepository.save(oldCycle);

        // Cycle 2, innings 2: batter A gets 10 extras (wides/byes) + 2 bat runs; batter B gets 4 bat runs.
        BallDelivery wideExtras = new BallDelivery(
                match, 70, 2, 2, 11, 1, "Extras Batter", "Arjun Nair",
                0, 5, ExtraType.WIDE, false, null
        );
        wideExtras.setTotalRuns(5);
        wideExtras.setLegalDelivery(false);
        deliveryRepository.save(wideExtras);

        BallDelivery byeExtras = new BallDelivery(
                match, 71, 2, 2, 11, 1, "Extras Batter", "Arjun Nair",
                0, 4, ExtraType.BYE, false, null
        );
        byeExtras.setTotalRuns(4);
        byeExtras.setLegalDelivery(true);
        deliveryRepository.save(byeExtras);

        BallDelivery realBatRuns = new BallDelivery(
                match, 72, 2, 2, 11, 2, "Bat Leader", "Arjun Nair",
                4, 0, ExtraType.NONE, false, null
        );
        realBatRuns.setTotalRuns(4);
        realBatRuns.setLegalDelivery(true);
        deliveryRepository.saveAndFlush(realBatRuns);

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Who is the top scorer?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Bat Leader")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("4 runs")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("extras excluded")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("cycle 2")));
    }

    @Test
    void returnsNotFoundForMissingMatchAndRejectsInvalidQuestions() throws Exception {
        mockMvc.perform(post("/api/matches/missing/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the score?\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\" \"}"))
                .andExpect(status().isBadRequest());
    }
}
