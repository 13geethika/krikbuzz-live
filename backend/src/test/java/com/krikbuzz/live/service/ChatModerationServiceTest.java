package com.krikbuzz.live.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.exception.ChatRateLimitException;
import com.krikbuzz.live.exception.ModeratedChatException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
        assertThrows(ModeratedChatException.class, () -> service.validateAndConsume("user:2", "what an assh0le"));

        // Blocked messages must not consume rate-limit slots, and ordinary cricket talk is allowed.
        String[] cricketTalk = {
                "Terrible bowling in the death overs.",
                "Drop him from the XI next match.",
                "They killed that chase in style!",
                "Dead pitch today, bowlers have nothing.",
                "Slaughtered that over for 18 runs!"
        };
        for (String message : cricketTalk) {
            assertDoesNotThrow(() -> service.validateAndConsume("user:2", message));
        }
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
