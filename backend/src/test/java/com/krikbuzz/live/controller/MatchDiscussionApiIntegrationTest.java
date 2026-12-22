package com.krikbuzz.live.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.FanParticipantRepository;
import com.krikbuzz.live.repository.MatchCommentaryRepository;
import com.krikbuzz.live.repository.MatchDiscussionMessageRepository;
import com.krikbuzz.live.repository.MatchInningsRepository;
import com.krikbuzz.live.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.repository.MatchPredictionRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchDiscussionApiIntegrationTest extends MatchIntegrationTestSupport {

    private static final String PARTICIPANT_ID = "local-phase7-user-01";
    private static final AtomicInteger REMOTE_ADDRESS_COUNTER = new AtomicInteger(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchDiscussionMessageRepository discussionRepository;

    @Autowired
    private FanParticipantRepository participantRepository;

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
    private String remoteAddress;

    @BeforeEach
    void setUp() {
        remoteAddress = "198.51.100." + REMOTE_ADDRESS_COUNTER.getAndUpdate(value -> value % 250 + 1);
        discussionRepository.deleteAll(discussionRepository.findAllByOrderByIdDesc());
        leaderboardRepository.deleteAll();
        predictionRepository.deleteAll();
        participantRepository.deleteAll();
        commentaryRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        inningsRepository.deleteAll();
        matchRepository.deleteAll();
        matchRepository.saveAndFlush(new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                20,
                2
        ));
    }

    @AfterEach
    void removeDiscussionRowsForOtherIntegrationTests() {
        discussionRepository.deleteAll(discussionRepository.findAllByOrderByIdDesc());
    }

    @Test
    void postsMessagesAndRepliesAndReturnsNewestFirst() throws Exception {
        long parentId = postMessage("demo", "Great shot through cover!").get("id").asLong();
        mockMvc.perform(withRemoteAddress(post("/api/matches/demo/discussion/{parentId}/replies", parentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Replying to that boundary.")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentMessageId").value(parentId))
                .andExpect(jsonPath("$.parentDisplayName", containsString("Local demo participant")));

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
        mockMvc.perform(withRemoteAddress(post("/api/matches/demo/discussion"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(" ")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(withRemoteAddress(post("/api/matches/demo/discussion"))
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
        mockMvc.perform(withRemoteAddress(post("/api/matches/other-match/discussion/{parentId}/replies", parentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson("Cross-match reply.")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/matches/missing/discussion"))
                .andExpect(status().isNotFound());
        mockMvc.perform(withRemoteAddress(post("/api/matches/missing/discussion"))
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
    void exposesChatContractWithAbuseModerationAndRateLimiting() throws Exception {
        mockMvc.perform(post("/api/matches/demo/chat")
                        .with(request -> {
                            request.setRemoteAddr(remoteAddress);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"go die\"}"))
                .andExpect(status().isUnprocessableEntity());

        String chatAddress = "203.0.113.42";
        for (int message = 0; message < 5; message++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                            .with(request -> {
                                request.setRemoteAddr(chatAddress);
                                return request;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Chat message " + message + "\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/matches/demo/chat")
                        .with(request -> {
                            request.setRemoteAddr(chatAddress);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"One too many\"}"))
                .andExpect(status().isTooManyRequests());
    }

    private JsonNode postMessage(String matchId, String content) throws Exception {
        return objectMapper.readTree(mockMvc.perform(withRemoteAddress(
                        post("/api/matches/{matchId}/discussion", matchId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson(content)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private String requestJson(String content) throws Exception {
        return objectMapper.writeValueAsString(new Request(PARTICIPANT_ID, content));
    }

    private MockHttpServletRequestBuilder withRemoteAddress(MockHttpServletRequestBuilder request) {
        return request.with(servletRequest -> {
            servletRequest.setRemoteAddr(remoteAddress);
            return servletRequest;
        });
    }

    private record Request(String participantId, String content) {
    }
}
