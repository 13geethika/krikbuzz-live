package com.krikbuzz.live.modules.matches.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.commentary.repository.MatchCommentaryRepository;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.matches.service.DeliveryOutcome;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import com.krikbuzz.live.modules.matches.service.DemoMatchService;
import com.krikbuzz.live.modules.matches.websocket.MatchWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.WebSocketExtension;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.CloseStatus;

import java.io.IOException;
import java.net.URI;
import java.net.InetSocketAddress;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchApiIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private BallDeliveryRepository ballDeliveryRepository;

    @Autowired
    private MatchCommentaryRepository commentaryRepository;

    @Autowired
    private MatchSimulationService matchSimulationService;

    @Autowired
    private DemoMatchService demoMatchService;

    @Autowired
    private MatchWebSocketHandler matchWebSocketHandler;

    @BeforeEach
    void setUp() {
        commentaryRepository.deleteAll();
        inningsRepository.deleteAll();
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

    @Test
    void rejectsHistoryLimitsAboveTheConfiguredMaximum() throws Exception {
        mockMvc.perform(get("/api/matches/demo/balls").param("cursor", "0").param("limit", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void boundsBallHistoryAndReturnsAnExclusiveNextCursor() throws Exception {
        for (int runs = 0; runs < 3; runs++) {
            matchSimulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(runs, 0, ExtraType.NONE, false, null)
            );
        }

        mockMvc.perform(get("/api/matches/demo/balls").param("cursor", "0").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(2))
                .andExpect(jsonPath("$.nextCursor").value(2))
                .andExpect(jsonPath("$.hasMore").value(true));

        mockMvc.perform(get("/api/matches/demo/balls").param("cursor", "2").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(3))
                .andExpect(jsonPath("$.nextCursor").value(3))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void completesTiedMatchAfterConfiguredOversAndPersistsBothInnings() {
        replaceDemoMatch(new Match(
                "finite-match", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE, 1, 2
        ));

        for (int ball = 0; ball < 6; ball++) {
            matchSimulationService.recordDelivery(
                    "finite-match", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }
        Match afterFirstInnings = matchRepository.findById("finite-match").orElseThrow();
        assertEquals(2, afterFirstInnings.getCurrentInnings());
        assertEquals(1, afterFirstInnings.getTargetRuns());

        for (int ball = 0; ball < 6; ball++) {
            matchSimulationService.recordDelivery(
                    "finite-match", "Oliver Bennett", "Arjun Nair",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }

        Match completed = matchRepository.findById("finite-match").orElseThrow();
        assertEquals(MatchStatus.COMPLETED, completed.getStatus());
        assertEquals("Match tied", completed.getResult());
        assertEquals(2, inningsRepository.findByMatch_IdOrderByInningsNumberAsc("finite-match").size());
        assertEquals(true, inningsRepository.findByMatch_IdAndInningsNumber("finite-match", 1)
                .orElseThrow().isCompleted());
        assertThrows(IllegalStateException.class, () -> matchSimulationService.recordDelivery(
                "finite-match", "Oliver Bennett", "Arjun Nair",
                new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
        ));
    }

    @Test
    void completesSuccessfulRunChaseAndStopsScheduledDeliveries() {
        replaceDemoMatch(new Match(
                "finite-match", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE, 20, 2
        ));
        matchSimulationService.recordDelivery(
                "finite-match", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
        );
        for (int wicket = 0; wicket < 10; wicket++) {
            matchSimulationService.recordDelivery(
                    "finite-match",
                    "Aarav Mehta",
                    "Jack Morgan",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, true, "BOWLED")
            );
        }

        assertEquals(2, matchRepository.findById("finite-match").orElseThrow().getCurrentInnings());

        matchSimulationService.recordDelivery(
                "finite-match", "Oliver Bennett", "Arjun Nair",
                new DeliveryOutcome(2, 0, ExtraType.NONE, false, null)
        );

        Match completed = matchRepository.findById("finite-match").orElseThrow();
        assertEquals(MatchStatus.COMPLETED, completed.getStatus());
        assertEquals("Summit Strikers won by 10 wickets", completed.getResult());
        assertEquals(2, inningsRepository.findByMatch_IdOrderByInningsNumberAsc("finite-match").size());
        assertThrows(IllegalStateException.class, () -> matchSimulationService.recordDelivery(
                "finite-match", "Oliver Bennett", "Arjun Nair",
                new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
        ));
    }

    @Test
    void rollsThroughSuccessiveDemoCyclesWithoutDeletingHistoryOrResettingTheSequence() throws Exception {
        replaceDemoMatch(new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE, 1, 2
        ));

        for (int ball = 0; ball < 12; ball++) {
            matchSimulationService.recordDelivery(
                    "demo",
                    ball < 6 ? "Aarav Mehta" : "Oliver Bennett",
                    ball < 6 ? "Jack Morgan" : "Arjun Nair",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }

        Match nextCycle = matchRepository.findById("demo").orElseThrow();
        assertEquals(MatchStatus.LIVE, nextCycle.getStatus());
        assertEquals(2, nextCycle.getCurrentCycle());
        assertEquals(1, nextCycle.getCurrentInnings());
        assertEquals(0, nextCycle.getTotalRuns());
        assertEquals(0, nextCycle.getWickets());
        assertEquals(0, nextCycle.getLegalBalls());
        assertEquals(12, nextCycle.getLastDeliverySeq());
        assertEquals(3, inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo").size());
        assertEquals(true, inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber("demo", 1, 1)
                .orElseThrow().isCompleted());
        assertEquals(true, inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber("demo", 1, 2)
                .orElseThrow().isCompleted());

        assertEquals(false, demoMatchService.initializeDemoMatch());
        assertEquals(2, nextCycle.getCurrentCycle());
        assertEquals(12, nextCycle.getLastDeliverySeq());

        BallDelivery nextDelivery = matchSimulationService.simulateNextDemoDelivery().orElseThrow();
        assertEquals(13, nextDelivery.getSeq());
        assertEquals(2, nextDelivery.getCycleNumber());
        assertEquals(1, nextDelivery.getInnings());
        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].currentCycle").value(2))
                .andExpect(jsonPath("$[0].currentInnings").value(1))
                .andExpect(jsonPath("$[0].innings[0].cycleNumber").value(1))
                .andExpect(jsonPath("$[0].innings[2].cycleNumber").value(2));

        int cycleTwoDeliveries = 0;
        while (matchRepository.findById("demo").orElseThrow().getCurrentCycle() == 2
                && cycleTwoDeliveries < 20) {
            Match current = matchRepository.findById("demo").orElseThrow();
            matchSimulationService.recordDelivery(
                    "demo",
                    current.getCurrentInnings() == 1 ? "Aarav Mehta" : "Oliver Bennett",
                    current.getCurrentInnings() == 1 ? "Jack Morgan" : "Arjun Nair",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
            cycleTwoDeliveries++;
        }

        Match thirdCycle = matchRepository.findById("demo").orElseThrow();
        assertEquals(3, thirdCycle.getCurrentCycle());
        assertEquals(5, inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo").size());
        assertEquals(true, inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber("demo", 2, 1)
                .orElseThrow().isCompleted());
        assertEquals(true, inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber("demo", 2, 2)
                .orElseThrow().isCompleted());
        org.junit.jupiter.api.Assertions.assertNotNull(
                inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber("demo", 2, 2)
                        .orElseThrow().getResult()
        );
        assertEquals(1, thirdCycle.getCurrentInnings());
        long sequenceBeforeThirdCycleDelivery = thirdCycle.getLastDeliverySeq();
        BallDelivery thirdCycleDelivery = matchSimulationService.simulateNextDemoDelivery().orElseThrow();
        assertEquals(sequenceBeforeThirdCycleDelivery + 1, thirdCycleDelivery.getSeq());
        assertEquals(3, thirdCycleDelivery.getCycleNumber());
    }

    @Test
    void broadcastsDeliveryOnlyAfterItsTransactionCommits() throws Exception {
        RecordingWebSocketSession session = new RecordingWebSocketSession(
                URI.create("ws://localhost/ws?matchId=demo&since=0")
        );
        matchWebSocketHandler.afterConnectionEstablished(session);

        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(4, 0, ExtraType.NONE, false, null)
        );

        assertEquals(1, session.sentMessages.size());
        matchWebSocketHandler.broadcast(new MatchEventMessage(
                MatchEventType.DELIVERY, "demo", 1, null, null, null, null
        ));
        assertEquals(1, session.sentMessages.size());
        org.junit.jupiter.api.Assertions.assertTrue(
                ((TextMessage) session.sentMessages.get(0)).getPayload().contains("\"type\":\"ball\"")
        );
        org.junit.jupiter.api.Assertions.assertTrue(
                ((TextMessage) session.sentMessages.get(0)).getPayload().contains("\"totalRuns\":4")
        );
        matchWebSocketHandler.afterConnectionClosed(session, CloseStatus.NORMAL);
    }

    private void replaceDemoMatch(Match match) {
        commentaryRepository.deleteAll();
        inningsRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        matchRepository.deleteAll();
        matchRepository.save(match);
    }

    private static class RecordingWebSocketSession implements WebSocketSession {

        private final URI uri;
        private final Map<String, Object> attributes = new HashMap<>();
        private final List<WebSocketMessage<?>> sentMessages = new ArrayList<>();
        private boolean open = true;
        private int textMessageSizeLimit;
        private int binaryMessageSizeLimit;

        private RecordingWebSocketSession(URI uri) {
            this.uri = uri;
        }

        @Override public String getId() { return "test-session"; }
        @Override public URI getUri() { return uri; }
        @Override public HttpHeaders getHandshakeHeaders() { return new HttpHeaders(); }
        @Override public Map<String, Object> getAttributes() { return attributes; }
        @Override public Principal getPrincipal() { return null; }
        @Override public InetSocketAddress getLocalAddress() { return null; }
        @Override public InetSocketAddress getRemoteAddress() { return null; }
        @Override public String getAcceptedProtocol() { return null; }
        @Override public void setTextMessageSizeLimit(int messageSizeLimit) { textMessageSizeLimit = messageSizeLimit; }
        @Override public int getTextMessageSizeLimit() { return textMessageSizeLimit; }
        @Override public void setBinaryMessageSizeLimit(int messageSizeLimit) { binaryMessageSizeLimit = messageSizeLimit; }
        @Override public int getBinaryMessageSizeLimit() { return binaryMessageSizeLimit; }
        @Override public List<WebSocketExtension> getExtensions() { return List.of(); }
        @Override public void sendMessage(WebSocketMessage<?> message) throws IOException { sentMessages.add(message); }
        @Override public boolean isOpen() { return open; }
        @Override public void close() { open = false; }
        @Override public void close(CloseStatus status) { open = false; }
    }
}
