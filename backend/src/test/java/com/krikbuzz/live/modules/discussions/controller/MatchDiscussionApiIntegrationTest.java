package com.krikbuzz.live.modules.discussions.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.commentary.repository.MatchCommentaryRepository;
import com.krikbuzz.live.modules.discussions.repository.MatchDiscussionMessageRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchPredictionRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchDiscussionApiIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchDiscussionMessageRepository discussionRepository;

    @Autowired
    private MatchPredictionRepository predictionRepository;

    @Autowired
    private MatchLeaderboardRepository leaderboardRepository;

    @Autowired
    private MatchCommentaryRepository commentaryRepository;

    @Autowired
    private BallDeliveryRepository ballDeliveryRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    private String fanToken;

    @BeforeEach
    void setUp() throws Exception {
        matchRepository.saveAndFlush(new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                20,
                2
        ));
        fanToken = signupAndGetToken("discussion-fan@example.com", "StrongPass123!", "Aarav Fan");
    }

    @Test
    void postsMessagesAndRepliesAndReturnsNewestFirst() throws Exception {
        long parentId = postMessage("demo", "Great shot through cover!").get("id").asLong();
        mockMvc.perform(post("/api/matches/demo/discussion/{parentId}/replies", parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Replying to that boundary.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentMessageId").value(parentId))
                .andExpect(jsonPath("$.parentDisplayName", containsString("Aarav Fan")));

        mockMvc.perform(get("/api/matches/demo/discussion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].content").value("Replying to that boundary."))
                .andExpect(jsonPath("$.messages[0].parentMessageId").value(parentId))
                .andExpect(jsonPath("$.messages[1].content").value("Great shot through cover!"))
                .andExpect(jsonPath("$.messages[1].parentMessageId").doesNotExist());
    }

    @Test
    void paginatesOlderMessagesAndRecoversByAscendingCursor() throws Exception {
        long firstMessageId = 0;
        for (int message = 1; message <= 5; message++) {
            long insertedId = postMessage("demo", "Message " + message).path("id").asLong();
            if (message == 1) firstMessageId = insertedId;
        }

        MvcResult newestPageResponse = mockMvc.perform(
                        get("/api/matches/demo/discussion").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn();
        JsonNode newestPage = objectMapper.readTree(newestPageResponse.getResponse().getContentAsString());
        long oldestOnPage = newestPage.path("messages").get(1).path("id").asLong();

        mockMvc.perform(get("/api/matches/demo/discussion")
                        .param("beforeId", Long.toString(oldestOnPage))
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].content").value("Message 3"))
                .andExpect(jsonPath("$.messages[1].content").value("Message 2"))
                .andExpect(jsonPath("$.hasMore").value(true));

        mockMvc.perform(get("/api/matches/demo/discussion")
                        .param("afterId", Long.toString(firstMessageId))
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].content").value("Message 3"))
                .andExpect(jsonPath("$.messages[1].content").value("Message 2"))
                .andExpect(jsonPath("$.hasMore").value(true));
    }

    @Test
    void validatesMessagesAndMatchScopedReplyTargets() throws Exception {
        mockMvc.perform(post("/api/matches/demo/discussion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Unauthenticated message")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/discussion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(" ")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/matches/demo/discussion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("x".repeat(501))))
                .andExpect(status().isBadRequest());

        long parentId = postMessage("demo", "Valid parent message.").get("id").asLong();
        matchRepository.saveAndFlush(new Match(
                "other-match",
                "Other Match",
                "Team One",
                "Team Two",
                MatchStatus.LIVE,
                20,
                2
        ));
        mockMvc.perform(post("/api/matches/other-match/discussion/{parentId}/replies", parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Cross-match reply.")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/matches/missing/discussion"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/matches/missing/discussion")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Message to missing match.")))
                .andExpect(status().isNotFound());
    }

    @Test
    void permitsDiscussionAfterMatchCompletionAndCapsThePageSize() throws Exception {
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setStatus(MatchStatus.COMPLETED);
        matchRepository.saveAndFlush(match);

        postMessage("demo", "The match is over, but discussion stays open.");
        mockMvc.perform(get("/api/matches/demo/discussion").param("limit", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/matches/demo/discussion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1));
    }

    @Test
    void exposesChatContractWithAuthAbuseModerationAndRateLimiting() throws Exception {
        mockMvc.perform(post("/api/matches/demo/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello without token\"}"))
                .andExpect(status().isUnauthorized());

        String chatToken = signupAndGetToken("chat-fan@example.com", "StrongPass123!", "Chat Fan");
        String secondToken = signupAndGetToken("chat-fan-2@example.com", "StrongPass123!", "Chat Fan Two");

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + chatToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"go die\"}"))
                .andExpect(status().isUnprocessableEntity());

        for (int message = 0; message < 5; message++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + chatToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Chat message " + message + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.displayName").value("Chat Fan"));
        }
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + chatToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"One too many\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        // Rate limiting is per authenticated user, so another fan can still post.
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello from another fan!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Chat Fan Two"));
    }

    private JsonNode postMessage(String matchId, String content) throws Exception {
        return objectMapper.readTree(mockMvc.perform(
                        post("/api/matches/{matchId}/discussion", matchId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestJson(content)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private String requestJson(String content) throws Exception {
        return objectMapper.writeValueAsString(new Request(content));
    }

    private String signupAndGetToken(String email, String password, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private record Request(String content) {
    }
}
