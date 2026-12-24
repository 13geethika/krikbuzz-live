package com.krikbuzz.live.modules.discussions.service;

import com.krikbuzz.live.modules.ai.service.GeminiProviderException;
import com.krikbuzz.live.modules.ai.service.GeminiTextGenerationClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.discussions.exception.ModeratedChatException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GeminiChatModeratorTest {

    @Test
    void blocksMessagesClassifiedAsAbusive() {
        GeminiChatModerator moderator = moderator((prompt, temperature, tokens) -> Optional.of("BLOCK"), true);
        ChatModerationService chat = new ChatModerationService(Clock.systemUTC(), moderator);
        assertThrows(ModeratedChatException.class, () -> chat.validateAndConsume("fan", "You are worthless"));
    }

    @Test
    void allowsOrdinaryDiscussion() {
        GeminiChatModerator moderator = moderator((prompt, temperature, tokens) -> Optional.of("ALLOW"), true);
        ChatModerationService chat = new ChatModerationService(Clock.systemUTC(), moderator);
        assertDoesNotThrow(() -> chat.validateAndConsume("fan", "That was a poor shot"));
    }

    @Test
    void retainsLocalModerationWhenProviderFails() {
        GeminiChatModerator moderator = moderator((prompt, temperature, tokens) -> {
            throw new GeminiProviderException("Unavailable");
        }, true);
        ChatModerationService chat = new ChatModerationService(Clock.systemUTC(), moderator);
        assertDoesNotThrow(() -> chat.validateAndConsume("fan", "Great innings"));
        assertThrows(ModeratedChatException.class, () -> chat.validateAndConsume("fan", "go die"));
    }

    @Test
    void doesNotCallProviderWhenDisabled() {
        AtomicInteger calls = new AtomicInteger();
        GeminiChatModerator moderator = moderator((prompt, temperature, tokens) -> {
            calls.incrementAndGet();
            return Optional.of("BLOCK");
        }, false);
        assertFalse(moderator.isAbusive("Great innings"));
        assertEquals(0, calls.get());
    }

    private GeminiChatModerator moderator(GeminiTextGenerationClient client, boolean enabled) {
        return new GeminiChatModerator(client, new ObjectMapper(), enabled);
    }
}
