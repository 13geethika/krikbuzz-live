package com.krikbuzz.live.controller;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.service.DeliveryOutcome;
import com.krikbuzz.live.service.MatchSimulationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private BallDeliveryRepository ballDeliveryRepository;

    @Autowired
    private MatchSimulationService matchSimulationService;

    @BeforeEach
    void setUp() {
        ballDeliveryRepository.deleteAll();
        matchRepository.deleteAll();
        matchRepository.save(new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        ));
    }

    @Test
    void returnsMatchScoreAndCalculatedOversAndRunRate() throws Exception {
        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(4, 0, ExtraType.NONE, false, null)
        );
        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
        );

        mockMvc.perform(get("/api/matches").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("demo"))
                .andExpect(jsonPath("$[0].team1").value("Harbor Hawks"))
                .andExpect(jsonPath("$[0].totalRuns").value(5))
                .andExpect(jsonPath("$[0].wickets").value(0))
                .andExpect(jsonPath("$[0].legalBalls").value(2))
                .andExpect(jsonPath("$[0].overs").value("0.2"))
                .andExpect(jsonPath("$[0].runRate").value(15.0));
    }

    @Test
    void returnsOnlyDeliveriesAfterTheRequestedSequenceInAscendingOrder() throws Exception {
        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null)
        );
        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(4, 0, ExtraType.NONE, false, null)
        );
        matchRepository.save(new Match(
                "other", "Other Match", "North Stars", "South Stars", MatchStatus.LIVE
        ));
        matchSimulationService.recordDelivery(
                "other", "Player A", "Player B",
                new DeliveryOutcome(6, 0, ExtraType.NONE, false, null)
        );

        mockMvc.perform(get("/api/matches/demo/balls").param("since", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(2))
                .andExpect(jsonPath("$.balls[0].seq").value(1))
                .andExpect(jsonPath("$.balls[0].legalDelivery").value(false))
                .andExpect(jsonPath("$.balls[1].seq").value(2))
                .andExpect(jsonPath("$.balls[1].totalRuns").value(4));

        mockMvc.perform(get("/api/matches/demo/balls").param("since", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(2));
    }

    @Test
    void returnsEmptyHistoryForKnownMatchAndNotFoundForUnknownMatch() throws Exception {
        mockMvc.perform(get("/api/matches/demo/balls").param("since", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls").isArray())
                .andExpect(jsonPath("$.balls.length()").value(0));

        mockMvc.perform(get("/api/matches/missing/balls"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsNegativeSequenceFilters() throws Exception {
        mockMvc.perform(get("/api/matches/demo/balls").param("since", "-1"))
                .andExpect(status().isBadRequest());
    }
}
