package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommentaryGenerationServiceTest {

    @Test
    void doesNotGenerateDuplicateCommentaryForTheSameEvent() {
        InMemoryPersistence persistence = new InMemoryPersistence();
        AtomicInteger providerCalls = new AtomicInteger();
        CommentaryGenerationService service = service(
                persistence,
                context -> {
                    providerCalls.incrementAndGet();
                    return Optional.of("A verified Gemini line.");
                }
        );

        service.generateFor(deliveryEvent());
        service.generateFor(deliveryEvent());

        assertEquals(1, providerCalls.get());
        assertEquals(1, persistence.saved.size());
        assertEquals(CommentarySource.GEMINI, persistence.saved.get(0).source());
    }

    @Test
    void usesPersistedFactFallbackWhenTheProviderFails() {
        InMemoryPersistence persistence = new InMemoryPersistence();
        CommentaryGenerationService service = service(
                persistence,
                context -> {
                    throw new CommentaryProviderException("provider unavailable");
                }
        );

        service.generateFor(deliveryEvent());

        assertEquals(1, persistence.saved.size());
        CommentaryResponse response = persistence.saved.get(0);
        assertEquals(CommentarySource.FALLBACK, response.source());
        assertTrue(response.text().contains("Aarav Mehta"));
        assertTrue(response.text().contains("Harbor Hawks"));
        assertTrue(response.text().contains("4/0"));
    }

    @Test
    void usesDeterministicFallbackWhenAiIsDisabled() {
        InMemoryPersistence persistence = new InMemoryPersistence();
        CommentaryGenerationService service = service(persistence, context -> Optional.empty());

        service.generateFor(deliveryEvent());

        assertEquals(CommentarySource.FALLBACK, persistence.saved.get(0).source());
    }

    @Test
    void rejectsGeneratedCommentaryContainingUnverifiedNumbers() {
        InMemoryPersistence persistence = new InMemoryPersistence();
        CommentaryGenerationService service = service(
                persistence,
                context -> Optional.of("Aarav Mehta has scored 200 runs.")
        );

        service.generateFor(deliveryEvent());

        assertEquals(CommentarySource.FALLBACK, persistence.saved.get(0).source());
        assertTrue(persistence.saved.get(0).text().contains("4/0"));
    }

    private CommentaryGenerationService service(
            InMemoryPersistence persistence,
            CommentaryProvider provider
    ) {
        return new CommentaryGenerationService(
                event -> Optional.of(context()),
                persistence,
                provider,
                new DeterministicCommentaryFallback()
        );
    }

    private CommentaryContext context() {
        return new CommentaryContext(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                CommentaryEventType.BOUNDARY,
                1,
                1,
                0,
                1,
                "Harbor Hawks",
                "Summit Strikers",
                "Aarav Mehta",
                "Jack Morgan",
                4,
                0,
                "NONE",
                4,
                false,
                null,
                4,
                0,
                1,
                "0.1",
                "LIVE",
                null
        );
    }

    private MatchEventMessage deliveryEvent() {
        return new MatchEventMessage(MatchEventType.DELIVERY, "demo", 1, null, null, null, null);
    }

    private static class InMemoryPersistence implements CommentaryPersistence {

        private final Set<String> eventKeys = new HashSet<>();
        private final List<CommentaryResponse> saved = new ArrayList<>();

        @Override
        public boolean exists(CommentaryContext context) {
            return eventKeys.contains(key(context));
        }

        @Override
        public Optional<CommentaryResponse> saveIfAbsent(
                CommentaryContext context,
                String text,
                CommentarySource source
        ) {
            if (!eventKeys.add(key(context))) {
                return Optional.empty();
            }
            CommentaryResponse response = new CommentaryResponse(
                    (long) saved.size() + 1,
                    context.matchId(),
                    context.deliverySeq(),
                    context.eventType(),
                    source,
                    context.innings(),
                    context.overNumber(),
                    context.ballNumber(),
                    context.batsman(),
                    context.bowler(),
                    text,
                    Instant.now()
            );
            saved.add(response);
            return Optional.of(response);
        }

        private String key(CommentaryContext context) {
            return context.matchId() + ":" + context.deliverySeq() + ":" + context.eventType();
        }
    }
}
