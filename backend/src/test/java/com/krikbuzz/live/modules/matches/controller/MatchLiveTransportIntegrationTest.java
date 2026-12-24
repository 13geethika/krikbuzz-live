package com.krikbuzz.live.modules.matches.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.matches.service.DeliveryOutcome;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:krikbuzz_socket_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "app.simulator.enabled=false"
})
@ActiveProfiles("test")
class MatchLiveTransportIntegrationTest extends MatchIntegrationTestSupport {

    @LocalServerPort private int port;
    @Autowired private MatchRepository matches;
    @Autowired private ObjectMapper mapper;
    @Autowired private MatchSimulationService simulation;

    @Test
    void postedDiscussionIsDeliveredOverTheMatchSocket() throws Exception {
        matches.saveAndFlush(new Match("transport", "Harbor vs Summit", "Mumbai Indians",
                "Chennai Super Kings", MatchStatus.LIVE));

        HttpClient client = HttpClient.newHttpClient();
        CompletableFuture<String> received = new CompletableFuture<>();
        WebSocket socket = client.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=transport&since=0"),
                        new WebSocket.Listener() {
                            private final StringBuilder text = new StringBuilder();

                            @Override
                            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                                text.append(data);
                                if (last) {
                                    received.complete(text.toString());
                                    text.setLength(0);
                                }
                                webSocket.request(1);
                                return null;
                            }

                            @Override
                            public void onError(WebSocket webSocket, Throwable error) {
                                received.completeExceptionally(error);
                            }
                        }).get(10, TimeUnit.SECONDS);
        try {
            HttpResponse<String> signupResponse = client.send(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/auth/signup"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"email\":\"transport@example.com\",\"password\":\"StrongPass123!\",\"name\":\"Transport Fan\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, signupResponse.statusCode());
            String token = mapper.readTree(signupResponse.body()).path("token").asText();

            HttpResponse<String> response = client.send(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/matches/transport/discussion"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + token)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"content\":\"Great finish!\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            JsonNode event = mapper.readTree(received.get(10, TimeUnit.SECONDS));
            assertEquals("DISCUSSION_MESSAGE", event.path("type").asText());
            assertEquals("transport", event.path("matchId").asText());
            assertEquals("Great finish!", event.path("discussionMessage").path("content").asText());
            assertEquals("Transport Fan", event.path("discussionMessage").path("displayName").asText());
        } finally {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Test complete").get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void replaysMissedDeliveriesInOrderThenSendsLiveDelivery() throws Exception {
        matches.saveAndFlush(new Match("transport", "Harbor vs Summit", "Mumbai Indians",
                "Chennai Super Kings", MatchStatus.LIVE));
        recordDelivery(1);
        recordDelivery(2);
        recordDelivery(3);

        ConnectedSocket connected = connect("transport", 1);
        try {
            assertEquals(2, message(connected.listener()).path("seq").asLong());
            assertEquals(3, message(connected.listener()).path("seq").asLong());

            recordDelivery(4);
            JsonNode live = message(connected.listener());
            assertEquals("ball", live.path("type").asText());
            assertEquals(4, live.path("seq").asLong());
            assertEquals(4, live.path("delivery").path("seq").asLong());
        } finally {
            close(connected.socket());
        }
    }

    @Test
    void reconnectsDuringSimulationFromItsLastConfirmedSequence() throws Exception {
        matches.saveAndFlush(new Match("demo", "Harbor vs Summit", "Mumbai Indians",
                "Chennai Super Kings", MatchStatus.LIVE));
        ConnectedSocket first = connect("demo", 0);
        long firstSequence;
        try {
            firstSequence = simulation.simulateNextDemoDelivery().orElseThrow().getSeq();
            assertEquals(firstSequence, message(first.listener()).path("seq").asLong());
        } finally {
            close(first.socket());
        }

        ConnectedSocket resumed = connect("demo", firstSequence);
        try {
            long nextSequence = simulation.simulateNextDemoDelivery().orElseThrow().getSeq();
            JsonNode event = message(resumed.listener());
            assertEquals("ball", event.path("type").asText());
            assertEquals(nextSequence, event.path("seq").asLong());
            assertEquals(firstSequence + 1, nextSequence);
        } finally {
            close(resumed.socket());
        }
    }

    @Test
    void deliversToFiftySimultaneousSubscribersAndMeasuresFanoutLatency() throws Exception {
        matches.saveAndFlush(new Match("transport", "Harbor vs Summit", "Mumbai Indians",
                "Chennai Super Kings", MatchStatus.LIVE));
        HttpClient client = HttpClient.newHttpClient();
        List<ConnectedSocket> connectedSockets = new ArrayList<>();
        try {
            List<CompletableFuture<ConnectedSocket>> connections = new ArrayList<>();
            for (int index = 0; index < 50; index++) {
                connections.add(connectAsync(client, "transport", 0));
            }
            for (CompletableFuture<ConnectedSocket> connection : connections) {
                connectedSockets.add(connection.get(15, TimeUnit.SECONDS));
            }

            long startedAt = System.nanoTime();
            recordDelivery(1);
            for (ConnectedSocket connected : connectedSockets) {
                JsonNode event = message(connected.listener());
                assertEquals("ball", event.path("type").asText());
                assertEquals(1, event.path("seq").asLong());
            }
            long latencyMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            System.out.println("50-subscriber delivery fanout latency: " + latencyMillis + " ms");
            assertTrue(latencyMillis < 3_000, "Fanout should complete within the 3-second simulation interval");
        } finally {
            for (ConnectedSocket connected : connectedSockets) {
                close(connected.socket());
            }
        }
    }

    private void recordDelivery(int runs) {
        simulation.recordDelivery("transport", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(runs, 0, ExtraType.NONE, false, null));
    }

    private ConnectedSocket connect(String matchId, long since) throws Exception {
        return connectAsync(HttpClient.newHttpClient(), matchId, since).get(10, TimeUnit.SECONDS);
    }

    private CompletableFuture<ConnectedSocket> connectAsync(HttpClient client, String matchId, long since) {
        QueueListener listener = new QueueListener();
        return client.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=" + matchId + "&since=" + since),
                        listener)
                .thenApply(socket -> new ConnectedSocket(socket, listener));
    }

    private JsonNode message(QueueListener listener) throws Exception {
        String text = listener.messages().poll(10, TimeUnit.SECONDS);
        assertNotNull(text, "Expected a WebSocket message before timeout");
        return mapper.readTree(text);
    }

    private void close(WebSocket socket) throws Exception {
        if (!socket.isOutputClosed()) {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Test complete").get(5, TimeUnit.SECONDS);
        }
    }

    private record ConnectedSocket(WebSocket socket, QueueListener listener) {
    }

    private static final class QueueListener implements WebSocket.Listener {
        private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        private final StringBuilder text = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public synchronized CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                messages.offer(text.toString());
                text.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            messages.offer("WEBSOCKET_ERROR:" + error.getMessage());
        }

        private BlockingQueue<String> messages() {
            return messages;
        }
    }
}
