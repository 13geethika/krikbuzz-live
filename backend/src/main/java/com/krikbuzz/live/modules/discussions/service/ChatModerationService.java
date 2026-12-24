package com.krikbuzz.live.modules.discussions.service;

import com.krikbuzz.live.modules.discussions.exception.ChatRateLimitException;
import com.krikbuzz.live.modules.discussions.exception.ModeratedChatException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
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
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern COLLAPSED_REPEATS_TO_TWO = Pattern.compile("(.)\\1{2,}");
    private static final Pattern COLLAPSED_REPEATS_TO_ONE = Pattern.compile("(.)\\1+");
    private static final Pattern MULTISPACE = Pattern.compile("\\s+");
    private static final Pattern ABUSIVE_PATTERN = Pattern.compile(
            "\\b(?:"
                    + "kill yourself|kys|go die|hope you die|you should die|i will kill you|i am going to kill you|"
                    + "shoot you|murder you|beat you up|hurt yourself|hang yourself|"
                    + "fuck you|fucking idiot|motherfucker|bitch|asshole|bastard|cunt|retard|retarded|nigger|faggot|slut|whore|"
                    + "piece of shit|eat shit|dumbass|scumbag|go to hell|"
                    + "idiot fan|trash human|worthless loser|pathetic loser"
                    + ")\\b"
    );
    private static final Pattern OBFUSCATED_COMPACT_PATTERN = Pattern.compile(
            "(?:killyourself|godie|hopeyoudie|youshoulddie|motherfucker|nigger|faggot|cunt|retard)"
    );
    private static final Pattern DOTTED_KYS = Pattern.compile("\\bk[\\s._-]*y[\\s._-]*s\\b");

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
        // Reject immediately (without calling Gemini) if user already hit 5/10s.
        long existingWait = currentRetryAfterSeconds(clientKey);
        if (existingWait > 0) {
            throw new ChatRateLimitException(existingWait);
        }

        // Local and AI moderation reject abusive text with HTTP 422 without consuming a chat slot.
        if (isLocallyAbusive(text) || aiModerator.isAbusive(text)) {
            throw new ModeratedChatException();
        }

        evictExpiredIfNeeded(clientKey);

        AtomicLong retryAfterSeconds = new AtomicLong(0);
        messageTimestamps.compute(clientKey, (key, existing) -> {
            Deque<Instant> timestamps = existing == null ? new ArrayDeque<>(MAX_MESSAGES) : existing;
            synchronized (timestamps) {
                Instant now = clock.instant();
                Instant cutoff = now.minus(WINDOW);
                pruneExpired(timestamps, cutoff);
                if (timestamps.size() >= MAX_MESSAGES) {
                    retryAfterSeconds.set(computeRetryAfterSeconds(now, timestamps.peekFirst()));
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

    private long currentRetryAfterSeconds(String clientKey) {
        Deque<Instant> existing = messageTimestamps.get(clientKey);
        if (existing == null) {
            return 0;
        }
        synchronized (existing) {
            Instant now = clock.instant();
            pruneExpired(existing, now.minus(WINDOW));
            if (existing.size() >= MAX_MESSAGES) {
                return computeRetryAfterSeconds(now, existing.peekFirst());
            }
            return 0;
        }
    }

    private void evictExpiredIfNeeded(String clientKey) {
        if (messageTimestamps.containsKey(clientKey) || messageTimestamps.size() < MAX_TRACKED_CLIENTS) {
            return;
        }
        Instant cutoff = clock.instant().minus(WINDOW);
        for (String key : messageTimestamps.keySet()) {
            messageTimestamps.computeIfPresent(key, (k, deque) -> {
                synchronized (deque) {
                    pruneExpired(deque, cutoff);
                    return deque.isEmpty() ? null : deque;
                }
            });
        }
        if (messageTimestamps.size() >= MAX_TRACKED_CLIENTS) {
            throw new ChatRateLimitException(
                    WINDOW.toSeconds(),
                    "Chat is temporarily at capacity. Please wait a moment and try again."
            );
        }
    }

    private long computeRetryAfterSeconds(Instant now, Instant oldest) {
        long waitMillis = oldest == null
                ? WINDOW.toMillis()
                : Math.max(1000L, Duration.between(now, oldest.plus(WINDOW)).toMillis());
        return (long) Math.ceil(waitMillis / 1000.0);
    }

    boolean isLocallyAbusive(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        if (DOTTED_KYS.matcher(nfkc).find()) {
            return true;
        }
        String leet = nfkc
                .replace('@', 'a')
                .replace('0', 'o')
                .replace('1', 'i')
                .replace('|', 'i')
                .replace('3', 'e')
                .replace('4', 'a')
                .replace('5', 's')
                .replace('7', 't')
                .replace('8', 'b')
                .replace('$', 's')
                .replace('!', 'i');
        String spaced = NON_ALPHANUMERIC_SPACE.matcher(leet).replaceAll(" ");
        String normalizedTwo = MULTISPACE.matcher(
                COLLAPSED_REPEATS_TO_TWO.matcher(spaced).replaceAll("$1$1")
        ).replaceAll(" ").strip();
        String normalizedOne = MULTISPACE.matcher(
                COLLAPSED_REPEATS_TO_ONE.matcher(spaced).replaceAll("$1")
        ).replaceAll(" ").strip();
        String compact = COLLAPSED_REPEATS_TO_ONE.matcher(
                NON_ALPHANUMERIC.matcher(leet).replaceAll("")
        ).replaceAll("$1");

        return ABUSIVE_PATTERN.matcher(normalizedTwo).find()
                || ABUSIVE_PATTERN.matcher(normalizedOne).find()
                || OBFUSCATED_COMPACT_PATTERN.matcher(compact).find();
    }

    private void pruneExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.removeFirst();
        }
    }
}
