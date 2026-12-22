package com.krikbuzz.live.controller;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.service.DeliveryOutcome;
import com.krikbuzz.live.service.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchWorkflowIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired private MockMvc mvc;
    @Autowired private MatchRepository matches;
    @Autowired private MatchSimulationService simulation;

    @Test
    void predictionScoreDiscussionAndAssistantFollowTheSameMatch() throws Exception {
        matches.saveAndFlush(new Match("workflow", "Harbor vs Summit", "Harbor Hawks",
                "Summit Strikers", MatchStatus.LIVE, 1, 2));

        mvc.perform(post("/api/matches/workflow/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"participantId":"local-workflow","innings":1,"overNumber":0,
                                 "predictedRunBucket":0,"wicketInOver":false}
                                """))
                .andExpect(status().isOk());

        for (int ball = 0; ball < 6; ball++) {
            simulation.recordDelivery("workflow", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(ball == 0 ? 4 : 0, 0, ExtraType.NONE, false, null));
        }

        mvc.perform(get("/api/matches/workflow/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].points").value(10));
        mvc.perform(get("/api/matches/workflow/balls").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(2))
                .andExpect(jsonPath("$.hasMore").value(true));

        simulation.recordDelivery("workflow", "Oliver Bennett", "Arjun Nair",
                new DeliveryOutcome(6, 0, ExtraType.NONE, false, null));
        mvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED"));

        mvc.perform(post("/api/matches/workflow/discussion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"participantId":"local-workflow","content":"What a finish!"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(get("/api/matches/workflow/discussion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].content").value("What a finish!"));
        mvc.perform(post("/api/matches/workflow/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"Summarize the match situation."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"));
    }
}
