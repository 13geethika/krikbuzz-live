package com.krikbuzz.live.service;

import com.krikbuzz.live.exception.ChatRateLimitException;
import com.krikbuzz.live.exception.ModeratedChatException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
public class ChatModerationService {

    static final int MAX_MESSAGES = 5;
    static final Duration WINDOW = Duration.ofSeconds(10);
    private static final int MAX_TRACKED_CLIENTS = 10_000;
    private static final Pattern NON_ALPHANUMERIC_SPACE = Pattern.compile("[^a-z0-9\\s]+");
    private static final Pattern COLLAPSED_REPEATS = Pattern.compile("(.)\\1{2,}");
    private static final Pattern MULTISPACE = Pattern.compile("\\s+");
    private static final Pattern ABUSIVE_PATTERN = Pattern.compile(
            "\\b(?:"
                    + "kill yourself|kys|go die|hope you die|should die|i will kill you|i am going to kill you|"
                    + "shoot you|murder you|beat you up|hurt yourself|hang yourself|"
                    + "fuck you|fucking idiot|motherfucker|bitch|asshole|bastard|cunt|retard|retarded|nigger|faggot|slut|whore|"
                    + "piece of shit|eat shit|dumbass|scumbag|go to hell|"
                    + "idiot fan|trash human|worthless loser|pathetic loser"
                    + ")\\b"
    );

    private final Clock clock;
    private final GeminiChatModerator aiModerator;
    private final Map<String, Deque<Instant>> messageTimestamps = new ConcurrentHashMap<>();

    @Autowired
    public ChatModerationService(GeminiChatModerator aiModerator) {
        this(Clock.systemUTC(), aiModerator);
    }

    ChatModerationService(Clock clock, GeminiChatModerator aiModerator) {
        this.clock = clock;
        this.aiModerator = aiModerator;
    }

    public void validateAndConsume(String clientKey, String text) {
        if (isLocallyAbusive(text) || aiModerator.isAbusive(text)) {
            throw new ModeratedChatException();
        }

        Instant now = clock.instant();
        Instant cutoff = now.minus(WINDOW);
        if (!messageTimestamps.containsKey(clientKey) && messageTimestamps.size() >= MAX_TRACKED_CLIENTS) {
            messageTimestamps.entrySet().removeIf(entry -> {
                synchronized (entry.getValue()) {
                    pruneExpired(entry.getValue(), cutoff);
                    return entry.getValue().isEmpty();
                }
            });
            if (messageTimestamps.size() >= MAX_TRACKED_CLIENTS) {
                throw new ChatRateLimitException(WINDOW.toSeconds());
            }
        }

        AtomicLong retryAfterSeconds = new AtomicLong(0);
        messageTimestamps.compute(clientKey, (key, existing) -> {
            Deque<Instant> timestamps = existing == null ? new ArrayDeque<>(MAX_MESSAGES) : existing;
            synchronized (timestamps) {
                pruneExpired(timestamps, cutoff);
                if (timestamps.size() >= MAX_MESSAGES) {
                    Instant oldest = timestamps.peekFirst();
                    long waitMillis = oldest == null
                            ? WINDOW.toMillis()
                            : Math.max(1000L, Duration.between(now, oldest.plus(WINDOW)).toMillis());
                    retryAfterSeconds.set((long) Math.ceil(waitMillis / 1000.0));
                    return timestamps;
                }
                timestamps.addLast(now);
                return timestamps;
            }
        });

        long retryAfter = retryAfterSeconds.get();
        if (retryAfter > 0) {
            throw new ChatRateLimitException(retryAfter);
        }
    }

    boolean isLocallyAbusive(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = normalizeForModeration(text);
        return ABUSIVE_PATTERN.matcher(normalized).find();
    }

    private String normalizeForModeration(String text) {
        String lower = text.toLowerCase(Locale.ROOT)
                .replace('@', 'a')
                .replace('0', 'o')
                .replace('1', 'i')
                .replace('3', 'e')
                .replace('4', 'a')
                .replace('5', 's')
                .replace('$', 's')
                .replace('!', 'i');
        String stripped = NON_ALPHANUMERIC_SPACE.matcher(lower).replaceAll(" ");
        String collapsed = COLLAPSED_REPEATS.matcher(stripped).replaceAll("$1$1");
        return MULTISPACE.matcher(collapsed).replaceAll(" ").strip();
    }

    private void pruneExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.removeFirst();
        }
    }
}
