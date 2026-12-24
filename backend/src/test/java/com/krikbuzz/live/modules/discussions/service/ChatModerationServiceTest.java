package com.krikbuzz.live.modules.discussions.service;

import com.krikbuzz.live.modules.ai.service.GeminiTextGenerationClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.discussions.exception.ChatRateLimitException;
import com.krikbuzz.live.modules.discussions.exception.ModeratedChatException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatModerationServiceTest {

    @Test
    void enforcesFiveMessagesPerTenSecondsSlidingWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-23T12:00:00Z"));
        GeminiChatModerator moderator = new GeminiChatModerator(
                mock(GeminiTextGenerationClient.class), new ObjectMapper(), false
        );
        ChatModerationService service = new ChatModerationService(clock, moderator);

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> service.validateAndConsume("user:1", "Great boundary!"));
            clock.advance(Duration.ofSeconds(1));
        }

        // At t=5s, 6th message within 10s must be rejected
        ChatRateLimitException limit = assertThrows(
                ChatRateLimitException.class,
                () -> service.validateAndConsume("user:1", "One too many")
        );
        assertTrue(limit.getRetryAfterSeconds() >= 1);

        // At t=10.001s, the first message at t=0s has expired from the 10s window
        clock.set(Instant.parse("2026-12-23T12:00:10.001Z"));
        assertDoesNotThrow(() -> service.validateAndConsume("user:1", "Now allowed again"));
    }

    @Test
    void blocksAbuseAndObfuscationsWithoutBlockingCricketCriticismOrConsumingRateSlots() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-23T12:00:00Z"));
        GeminiChatModerator moderator = new GeminiChatModerator(
                mock(GeminiTextGenerationClient.class), new ObjectMapper(), false
        );
        ChatModerationService service = new ChatModerationService(clock, moderator);

        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "go die"));
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "fucking id1ot"));
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "kys"));
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "k.y.s"));
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "fuuuuck you"));
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "what an assh0le"));

        // Blocked messages must not consume rate-limit slots, and ordinary cricket talk is allowed.
        String[] cricketTalk = {
                "Terrible bowling in the death overs.",
                "Drop him from the XI next match.",
                "They killed that chase in style!",
                "Dead pitch today, bowlers have nothing.",
                "The ball should die on contact with that pitch."
        };
        for (String message : cricketTalk) {
            assertDoesNotThrow(() -> service.validateAndConsume("user:2", message));
        }
    }

    @Test
    void skipsAiModerationWhenUserIsAlreadyRateLimitedAndEnforcesConcurrentLimit() throws Exception {
        AtomicInteger aiCalls = new AtomicInteger();
        GeminiTextGenerationClient client = (prompt, temperature, maxTokens) -> {
            aiCalls.incrementAndGet();
            return Optional.of("ALLOW");
        };
        ChatModerationService service = new ChatModerationService(
                new MutableClock(Instant.parse("2026-12-23T12:00:00Z")),
                new GeminiChatModerator(client, new ObjectMapper(), true)
        );

        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(10);
        AtomicInteger allowed = new AtomicInteger();
        AtomicInteger limited = new AtomicInteger();
        for (int i = 0; i < 10; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    service.validateAndConsume("user:burst", "Nice shot!");
                    allowed.incrementAndGet();
                } catch (ChatRateLimitException exception) {
                    limited.incrementAndGet();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertEquals(5, allowed.get());
        assertEquals(5, limited.get());

        // Subsequent message while rate-limited must NOT call Gemini.
        int callsBefore = aiCalls.get();
        assertThrows(ChatRateLimitException.class, () -> service.validateAndConsume("user:burst", "Blocked by limit"));
        assertEquals(callsBefore, aiCalls.get());
    }

    @Test
    void invokesAiModerationAndBlocksWhenModelRepliesBlock() {
        GeminiTextGenerationClient client = mock(GeminiTextGenerationClient.class);
        when(client.generate(anyString(), anyDouble(), anyInt())).thenReturn(Optional.of("BLOCK"));
        GeminiChatModerator moderator = new GeminiChatModerator(client, new ObjectMapper(), true);
        ChatModerationService service = new ChatModerationService(
                new MutableClock(Instant.parse("2026-12-23T12:00:00Z")),
                moderator
        );

        assertThrows(
                ModeratedChatException.class,
                () -> service.validateAndConsume("user:3", "Subtle targeted harassment")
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

        void set(Instant instant) {
            current.set(instant);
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
