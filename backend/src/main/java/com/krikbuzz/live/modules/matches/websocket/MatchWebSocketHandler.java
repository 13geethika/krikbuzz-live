package com.krikbuzz.live.modules.matches.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.matches.dto.BallResponse;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.matches.dto.MatchScoreUpdate;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.regex.Pattern;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(MatchWebSocketHandler.class);
    private static final Pattern VALID_MATCH_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final int REPLAY_PAGE_SIZE = 100;

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository ballDeliveryRepository;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<String, Set<Subscriber>> subscribersByMatch = new ConcurrentHashMap<>();

    public MatchWebSocketHandler(
            MatchRepository matchRepository,
            BallDeliveryRepository ballDeliveryRepository,
            ObjectMapper objectMapper
    ) {
        this.matchRepository = matchRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Subscription subscription = subscriptionFrom(session);
        if (subscription == null || !matchRepository.existsById(subscription.matchId())) {
            session.close(new CloseStatus(1008, "Invalid match subscription"));
            return;
        }

        Subscriber subscriber = new Subscriber(session, subscription.since());
        subscribersByMatch.computeIfAbsent(subscription.matchId(), ignored -> new CopyOnWriteArraySet<>())
                .add(subscriber);
        try {
            replaySubscriber(subscription.matchId(), subscriber);
        } catch (RuntimeException | IOException exception) {
            logger.error("Could not replay match deliveries to WebSocket session {}.", session.getId(), exception);
            removeSubscriber(subscription.matchId(), subscriber);
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSubscriber(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        logger.warn("WebSocket transport error for session {}.", session.getId(), exception);
        removeSubscriber(session);
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    public void broadcast(MatchEventMessage event) {
        Set<Subscriber> subscribers = subscribersByMatch.get(event.matchId());
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }

        for (Subscriber subscriber : subscribers) {
            boolean recoverGap = false;
            try {
                synchronized (subscriber) {
                    if (!subscriber.session().isOpen()) {
                        removeSubscriber(event.matchId(), subscriber);
                        continue;
                    }
                    if (event.type() == MatchEventType.DELIVERY) {
                        if (event.seq() <= subscriber.lastSentSequence()) {
                            continue;
                        }
                        if (subscriber.replaying() || event.seq() > subscriber.lastSentSequence() + 1) {
                            subscriber.bufferedDeliveries().putIfAbsent(event.seq(), event);
                            recoverGap = !subscriber.replaying();
                            if (recoverGap) {
                                subscriber.replaying(true);
                            }
                        } else {
                            sendLiveBall(subscriber, event);
                        }
                    } else if (subscriber.replaying()) {
                        subscriber.bufferedOtherEvents().add(event);
                    } else {
                        sendEvent(subscriber, event);
                    }
                }
                if (recoverGap) {
                    replaySubscriber(event.matchId(), subscriber);
                }
            } catch (IOException | RuntimeException exception) {
                logger.warn("Could not send match event to WebSocket session {}.", subscriber.session().getId(),
                        exception);
                removeSubscriber(event.matchId(), subscriber);
                closeFailedSubscriber(subscriber);
            }
        }
    }

    private void replaySubscriber(String matchId, Subscriber subscriber) throws IOException {
        while (subscriber.session().isOpen()) {
            long latestSequence = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalStateException("Subscribed match disappeared."))
                    .getLastDeliverySeq();
            long cursor;
            synchronized (subscriber) {
                cursor = subscriber.lastSentSequence();
            }

            if (cursor < latestSequence) {
                List<BallDelivery> deliveries = ballDeliveryRepository
                        .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                                matchId, cursor, PageRequest.of(0, REPLAY_PAGE_SIZE)
                        );
                if (deliveries.isEmpty()) {
                    throw new IllegalStateException("Delivery history has a gap after sequence " + cursor + ".");
                }
                synchronized (subscriber) {
                    for (BallDelivery delivery : deliveries) {
                        if (delivery.getSeq() <= subscriber.lastSentSequence()) {
                            continue;
                        }
                        if (delivery.getSeq() != subscriber.lastSentSequence() + 1) {
                            throw new IllegalStateException(
                                    "Delivery history is not contiguous at sequence " + delivery.getSeq() + "."
                            );
                        }
                        sendBall(subscriber, toBallMessage(matchId, delivery));
                        subscriber.setLastSentSequence(delivery.getSeq());
                    }
                }
                continue;
            }

            boolean retryReplay;
            synchronized (subscriber) {
                if (!subscriber.bufferedDeliveries().isEmpty()) {
                    subscriber.bufferedDeliveries().headMap(subscriber.lastSentSequence() + 1).clear();
                }
                retryReplay = !subscriber.bufferedDeliveries().isEmpty();
                if (!retryReplay) {
                    subscriber.replaying(false);
                    for (MatchEventMessage event : subscriber.bufferedOtherEvents()) {
                        sendEvent(subscriber, event);
                    }
                    subscriber.bufferedOtherEvents().clear();
                    return;
                }
            }
        }
    }

    private void sendLiveBall(Subscriber subscriber, MatchEventMessage event) throws IOException {
        sendEvent(subscriber, event);
        subscriber.setLastSentSequence(event.seq());
    }

    private void sendEvent(Subscriber subscriber, MatchEventMessage event) throws IOException {
        if (event.type() == MatchEventType.DELIVERY) {
            sendBall(subscriber, new BallMessage(
                    "ball", event.matchId(), event.seq(), event.delivery(), event.score()
            ));
            return;
        }
        subscriber.session().sendMessage(new TextMessage(objectMapper.writeValueAsString(event)));
    }

    private void sendBall(Subscriber subscriber, BallMessage message) throws IOException {
        subscriber.session().sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
    }

    private BallMessage toBallMessage(String matchId, BallDelivery delivery) {
        return new BallMessage(
                "ball",
                matchId,
                delivery.getSeq(),
                new BallResponse(
                        delivery.getSeq(),
                        delivery.getCycleNumber(),
                        delivery.getInnings(),
                        delivery.getOverNumber(),
                        delivery.getBallNumber(),
                        delivery.getBatsman(),
                        delivery.getBowler(),
                        delivery.getRuns(),
                        delivery.getExtras(),
                        delivery.getExtraType().name(),
                        delivery.getTotalRuns(),
                        delivery.isWicket(),
                        delivery.getWicketType(),
                        delivery.isLegalDelivery()
                ),
                null
        );
    }

    private Subscription subscriptionFrom(WebSocketSession session) {
        if (session.getUri() == null || !"/ws".equals(session.getUri().getPath())) {
            return null;
        }

        String matchId = null;
        long since = 0;
        String query = session.getUri().getRawQuery();
        if (query != null) {
            for (String part : query.split("&")) {
                String[] pair = part.split("=", 2);
                String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.length == 2 ? pair[1] : "", StandardCharsets.UTF_8);
                if ("matchId".equals(key)) {
                    matchId = value;
                } else if ("since".equals(key)) {
                    try {
                        since = Long.parseLong(value);
                    } catch (NumberFormatException exception) {
                        return null;
                    }
                }
            }
        }
        if (matchId == null || !VALID_MATCH_ID.matcher(matchId).matches() || since < 0) {
            return null;
        }
        return new Subscription(matchId, since);
    }

    private void removeSubscriber(WebSocketSession session) {
        subscribersByMatch.forEach((matchId, subscribers) ->
                subscribers.stream()
                        .filter(subscriber -> subscriber.session().getId().equals(session.getId()))
                        .findFirst()
                        .ifPresent(subscriber -> removeSubscriber(matchId, subscriber))
        );
    }

    private void removeSubscriber(String matchId, Subscriber subscriber) {
        subscribersByMatch.computeIfPresent(matchId, (ignored, subscribers) -> {
            subscribers.remove(subscriber);
            return subscribers.isEmpty() ? null : subscribers;
        });
    }

    private void closeFailedSubscriber(Subscriber subscriber) {
        if (!subscriber.session().isOpen()) {
            return;
        }
        try {
            subscriber.session().close(CloseStatus.SERVER_ERROR);
        } catch (IOException closeException) {
            logger.warn("Could not close failed WebSocket session {}.", subscriber.session().getId(), closeException);
        }
    }

    private record Subscription(String matchId, long since) {
    }

    private record BallMessage(
            String type,
            String matchId,
            long seq,
            BallResponse delivery,
            MatchScoreUpdate score
    ) {
    }

    private static final class Subscriber {
        private final WebSocketSession session;
        private final TreeMap<Long, MatchEventMessage> bufferedDeliveries = new TreeMap<>();
        private final List<MatchEventMessage> bufferedOtherEvents = new ArrayList<>();
        private long lastSentSequence;
        private boolean replaying = true;

        private Subscriber(WebSocketSession session, long since) {
            this.session = session;
            this.lastSentSequence = since;
        }

        private WebSocketSession session() {
            return session;
        }

        private TreeMap<Long, MatchEventMessage> bufferedDeliveries() {
            return bufferedDeliveries;
        }

        private List<MatchEventMessage> bufferedOtherEvents() {
            return bufferedOtherEvents;
        }

        private long lastSentSequence() {
            return lastSentSequence;
        }

        private void setLastSentSequence(long sequence) {
            lastSentSequence = sequence;
        }

        private boolean replaying() {
            return replaying;
        }

        private void replaying(boolean replaying) {
            this.replaying = replaying;
        }
    }
}
