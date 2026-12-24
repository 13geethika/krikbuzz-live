package com.krikbuzz.live.modules.matches.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.matches.service.DeliveryOutcome;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchWorkflowIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MatchRepository matches;
    @Autowired private MatchSimulationService simulation;

    @Test
    void predictionScoreDiscussionAndAssistantFollowTheSameMatch() throws Exception {
        matches.saveAndFlush(new Match("workflow", "Harbor vs Summit", "Mumbai Indians",
                "Chennai Super Kings", MatchStatus.LIVE, 1, 2));

        MvcResult signup = mvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"workflow@example.com\",\"password\":\"StrongPass123!\",\"name\":\"Workflow Fan\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(signup.getResponse().getContentAsString()).path("token").asText();

        mvc.perform(post("/api/matches/workflow/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":0,"bucket":"0-5","wicketInOver":false}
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"What a finish!"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(get("/api/matches/workflow/discussion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].content").value("What a finish!"))
                .andExpect(jsonPath("$.messages[0].displayName").value("Workflow Fan"));
        mvc.perform(post("/api/matches/workflow/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"Summarize the match situation."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"));
    }
}
