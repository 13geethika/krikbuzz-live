package com.krikbuzz.live.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.MatchRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:krikbuzz_socket_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"
})
@ActiveProfiles("test")
class MatchLiveTransportIntegrationTest extends MatchIntegrationTestSupport {

    @LocalServerPort private int port;
    @Autowired private MatchRepository matches;
    @Autowired private ObjectMapper mapper;

    @Test
    void postedDiscussionIsDeliveredOverTheMatchSocket() throws Exception {
        matches.saveAndFlush(new Match("transport", "Harbor vs Summit", "Harbor Hawks",
                "Summit Strikers", MatchStatus.LIVE));

        HttpClient client = HttpClient.newHttpClient();
        CompletableFuture<String> received = new CompletableFuture<>();
        WebSocket socket = client.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws/matches/transport"),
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
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/matches/transport/discussion"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"participantId\":\"local-transport\",\"content\":\"Great finish!\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            JsonNode event = mapper.readTree(received.get(10, TimeUnit.SECONDS));
            assertEquals("DISCUSSION_MESSAGE", event.path("type").asText());
            assertEquals("transport", event.path("matchId").asText());
            assertEquals("Great finish!", event.path("discussionMessage").path("content").asText());
        } finally {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Test complete").get(5, TimeUnit.SECONDS);
        }
    }
}
