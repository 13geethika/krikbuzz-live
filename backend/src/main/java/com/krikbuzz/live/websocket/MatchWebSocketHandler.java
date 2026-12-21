package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.MatchEventMessage;
import com.krikbuzz.live.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.regex.Pattern;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(MatchWebSocketHandler.class);
    private static final Pattern VALID_MATCH_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final MatchRepository matchRepository;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<String, Set<WebSocketSession>> sessionsByMatch = new ConcurrentHashMap<>();

    public MatchWebSocketHandler(MatchRepository matchRepository, ObjectMapper objectMapper) {
        this.matchRepository = matchRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        String matchId = matchIdFrom(session);
        if (matchId == null || !matchRepository.existsById(matchId)) {
            session.close(new CloseStatus(1008, "Unknown match"));
            return;
        }
        sessionsByMatch.computeIfAbsent(matchId, ignored -> new CopyOnWriteArraySet<>()).add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        logger.warn("WebSocket transport error for session {}.", session.getId(), exception);
        removeSession(session);
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    public void broadcast(MatchEventMessage event) {
        Set<WebSocketSession> sessions = sessionsByMatch.get(event.matchId());
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        final TextMessage message;
        try {
            message = new TextMessage(objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException exception) {
            logger.error("Could not serialize match event for match '{}'.", event.matchId(), exception);
            return;
        }

        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                removeSession(event.matchId(), session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (IOException exception) {
                logger.warn("Could not send match event to WebSocket session {}.", session.getId(), exception);
                removeSession(event.matchId(), session);
                try {
                    session.close(CloseStatus.SERVER_ERROR);
                } catch (IOException closeException) {
                    logger.warn("Could not close failed WebSocket session {}.", session.getId(), closeException);
                }
            }
        }
    }

    private void removeSession(WebSocketSession session) {
        String matchId = matchIdFrom(session);
        if (matchId != null) {
            removeSession(matchId, session);
        }
    }

    private void removeSession(String matchId, WebSocketSession session) {
        sessionsByMatch.computeIfPresent(matchId, (ignored, sessions) -> {
            sessions.remove(session);
            return sessions.isEmpty() ? null : sessions;
        });
    }

    private String matchIdFrom(WebSocketSession session) {
        if (session.getUri() == null) {
            return null;
        }
        String path = session.getUri().getPath();
        String prefix = "/ws/matches/";
        if (path == null || !path.startsWith(prefix)) {
            return null;
        }
        String matchId = path.substring(prefix.length());
        return VALID_MATCH_ID.matcher(matchId).matches() ? matchId : null;
    }
}
