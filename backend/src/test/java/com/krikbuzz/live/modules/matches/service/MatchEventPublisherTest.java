package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageResponse;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.predictions.dto.PredictionResponse;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchEventPublisherTest {

    @Test
    void publishesDeliveryDetailsAndTheUpdatedScoreSnapshot() {
        List<Object> events = new ArrayList<>();
        ApplicationEventPublisher applicationEvents = events::add;
        CricketScoringService scoringService = new CricketScoringService();
        MatchEventPublisher publisher = new MatchEventPublisher(applicationEvents, scoringService);
        Match match = new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        );
        BallDelivery delivery = new BallDelivery(
                match, 1, 1, 0, 1, "Aarav Mehta", "Jack Morgan",
                4, 0, ExtraType.NONE, false, null
        );
        scoringService.applyDelivery(match, delivery);
        match.setLastDeliverySeq(1);

        publisher.publishDelivery(match, delivery);

        MatchEventMessage event = (MatchEventMessage) events.get(0);
        assertEquals(MatchEventType.DELIVERY, event.type());
        assertEquals("demo", event.matchId());
        assertEquals(1, event.seq());
        assertEquals("Aarav Mehta", event.delivery().batsman());
        assertEquals(4, event.score().totalRuns());
        assertEquals(1, event.score().lastDeliverySeq());
    }

    @Test
    void includesCompletedInningsDetailsInLifecycleEvents() {
        List<Object> events = new ArrayList<>();
        MatchEventPublisher publisher = new MatchEventPublisher(events::add, new CricketScoringService());
        Match match = new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        );
        MatchInnings innings = new MatchInnings(
                match, 1, "Harbor Hawks", "Summit Strikers", null
        );
        innings.setTotalRuns(120);
        innings.setWickets(10);
        innings.setLegalBalls(118);
        innings.setCompleted(true);

        publisher.publishInningsCompleted(match, new BallDelivery(
                match, 12, 1, 19, 4, "Aarav Mehta", "Jack Morgan",
                0, 0, ExtraType.NONE, true, "BOWLED"
        ), innings);

        MatchEventMessage event = (MatchEventMessage) events.get(0);
        assertEquals(MatchEventType.INNINGS_COMPLETED, event.type());
        assertEquals(120, event.completedInnings().runs());
        assertEquals(10, event.completedInnings().wickets());
    }

    @Test
    void publishesPersistedCommentaryAsAMatchEvent() {
        List<Object> events = new ArrayList<>();
        MatchEventPublisher publisher = new MatchEventPublisher(events::add, new CricketScoringService());
        CommentaryResponse commentary = new CommentaryResponse(
                7L,
                "demo",
                12,
                CommentaryEventType.WICKET,
                CommentarySource.FALLBACK,
                1,
                2,
                1,
                "Aarav Mehta",
                "Jack Morgan",
                "Aarav Mehta is out.",
                java.time.Instant.parse("2025-01-01T10:00:00Z")
        );

        publisher.publishCommentary(commentary);

        MatchEventMessage event = (MatchEventMessage) events.get(0);
        assertEquals(MatchEventType.COMMENTARY, event.type());
        assertEquals("demo", event.matchId());
        assertEquals(12, event.seq());
        assertEquals(commentary, event.commentary());
    }

    @Test
    void publishesResolvedPredictionThroughTheMatchEventStream() {
        List<Object> events = new ArrayList<>();
        MatchEventPublisher publisher = new MatchEventPublisher(events::add, new CricketScoringService());
        PredictionResponse prediction = new PredictionResponse(
                17L,
                "demo",
                "local-demo-player-01",
                "Local demo participant #er-01",
                1,
                1,
                0,
                0,
                false,
                4,
                0,
                false,
                10,
                true,
                java.time.Instant.parse("2025-01-01T10:00:00Z"),
                java.time.Instant.parse("2025-01-01T10:03:00Z")
        );

        publisher.publishPredictionResolved("demo", 6, prediction);

        MatchEventMessage event = (MatchEventMessage) events.get(0);
        assertEquals(MatchEventType.PREDICTION_RESOLVED, event.type());
        assertEquals("demo", event.matchId());
        assertEquals(6, event.seq());
        assertEquals(prediction, event.prediction());
    }

    @Test
    void publishesPersistedDiscussionMessageThroughTheMatchEventStream() {
        List<Object> events = new ArrayList<>();
        MatchEventPublisher publisher = new MatchEventPublisher(events::add, new CricketScoringService());
        DiscussionMessageResponse message = new DiscussionMessageResponse(
                41,
                "demo",
                "local-demo-player-01",
                "Local demo participant #er-01",
                "Great shot!",
                null,
                null,
                java.time.Instant.parse("2025-01-01T10:00:00Z")
        );

        publisher.publishDiscussionMessage(message);

        MatchEventMessage event = (MatchEventMessage) events.get(0);
        assertEquals(MatchEventType.DISCUSSION_MESSAGE, event.type());
        assertEquals("demo", event.matchId());
        assertEquals(message, event.discussionMessage());
    }
}
