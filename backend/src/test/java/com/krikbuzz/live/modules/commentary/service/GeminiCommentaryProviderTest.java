package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.ai.service.GeminiProviderException;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiCommentaryProviderTest {

    @Test
    void reservesHeadroomAndPrioritizesKeyMomentsWithinMinuteCap() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-24T06:00:00Z"));
        AtomicInteger calls = new AtomicInteger();
        GeminiCommentaryProvider provider = new GeminiCommentaryProvider(
                (prompt, temp, maxTokens) -> {
                    calls.incrementAndGet();
                    return Optional.of("Nice delivery.");
                },
                true,
                8,
                Duration.ofSeconds(8),
                Duration.ofSeconds(4),
                clock
        );

        assertTrue(provider.generate(context(CommentaryEventType.DELIVERY, 1)).isPresent());
        // 3s later: normal delivery is skipped to protect free-tier quota
        clock.advance(Duration.ofSeconds(3));
        assertTrue(provider.generate(context(CommentaryEventType.DELIVERY, 2)).isEmpty());
        // 4s after first call: key moment (wicket) is allowed
        clock.advance(Duration.ofSeconds(1));
        assertTrue(provider.generate(context(CommentaryEventType.WICKET, 3)).isPresent());
        assertEquals(2, calls.get());
    }

    @Test
    void backsOffAfterHttp429Response() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-24T06:00:00Z"));
        AtomicInteger calls = new AtomicInteger();
        GeminiCommentaryProvider provider = new GeminiCommentaryProvider(
                (prompt, temp, maxTokens) -> {
                    calls.incrementAndGet();
                    throw new GeminiProviderException("Gemini returned HTTP 429 (RESOURCE_EXHAUSTED).");
                },
                true,
                8,
                Duration.ofSeconds(0),
                Duration.ofSeconds(0),
                clock
        );

        assertThrows(CommentaryProviderException.class,
                () -> provider.generate(context(CommentaryEventType.DELIVERY, 1)));
        // During 30s cooldown, provider does not hammer Gemini again
        clock.advance(Duration.ofSeconds(10));
        assertTrue(provider.generate(context(CommentaryEventType.WICKET, 2)).isEmpty());
        assertEquals(1, calls.get());
        // After cooldown expires, provider retries
        clock.advance(Duration.ofSeconds(25));
        assertThrows(CommentaryProviderException.class,
                () -> provider.generate(context(CommentaryEventType.DELIVERY, 3)));
        assertEquals(2, calls.get());
    }

    private CommentaryContext context(CommentaryEventType type, long seq) {
        return new CommentaryContext(
                "demo", "Harbor vs Summit", type, seq, 1, 0, (int) seq,
                "Mumbai Indians", "Chennai Super Kings", "Aarav Mehta", "Jack Morgan",
                type == CommentaryEventType.WICKET ? 0 : 1, 0, "NONE",
                type == CommentaryEventType.WICKET ? 0 : 1,
                type == CommentaryEventType.WICKET,
                type == CommentaryEventType.WICKET ? "BOWLED" : null,
                10, 1, (int) seq, "0." + seq, "LIVE", null
        );
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant start) {
            this.current = new AtomicReference<>(start);
        }

        void advance(Duration duration) {
            current.updateAndGet(now -> now.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
