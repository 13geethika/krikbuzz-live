package com.krikbuzz.live.service;

import com.krikbuzz.live.exception.ChatRateLimitException;
import com.krikbuzz.live.exception.ModeratedChatException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

@Service
public class ChatModerationService {

    private static final int MAX_MESSAGES = 5;
    private static final Duration WINDOW = Duration.ofSeconds(30);
    private static final int MAX_TRACKED_CLIENTS = 10_000;
    private static final Pattern ABUSIVE_THREAT = Pattern.compile(
            "\\b(?:kill yourself|go die|i will kill you|i am going to kill you)\\b"
    );

    private final Clock clock;
    private final GeminiChatModerator aiModerator;
    private final Map<String, RateWindow> rateWindows = new ConcurrentHashMap<>();

    @Autowired
    public ChatModerationService(GeminiChatModerator aiModerator) {
        this(Clock.systemUTC(), aiModerator);
    }

    ChatModerationService(Clock clock, GeminiChatModerator aiModerator) {
        this.clock = clock;
        this.aiModerator = aiModerator;
    }

    public void validateAndConsume(String clientKey, String text) {
        String normalized = text.toLowerCase(Locale.ROOT);
        if (ABUSIVE_THREAT.matcher(normalized).find() || aiModerator.isAbusive(text)) {
            throw new ModeratedChatException();
        }

        Instant now = clock.instant();
        if (!rateWindows.containsKey(clientKey) && rateWindows.size() >= MAX_TRACKED_CLIENTS) {
            rateWindows.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
            if (rateWindows.size() >= MAX_TRACKED_CLIENTS) {
                throw new ChatRateLimitException();
            }
        }
        AtomicBoolean allowed = new AtomicBoolean();
        RateWindow updated = rateWindows.compute(clientKey, (key, current) -> {
            if (current == null || !now.isBefore(current.expiresAt())) {
                allowed.set(true);
                return new RateWindow(now.plus(WINDOW), 1);
            }
            if (current.count() >= MAX_MESSAGES) {
                return current;
            }
            allowed.set(true);
            return new RateWindow(current.expiresAt(), current.count() + 1);
        });
        if (!allowed.get()) {
            throw new ChatRateLimitException();
        }
    }

    private record RateWindow(Instant expiresAt, int count) {
    }
}
