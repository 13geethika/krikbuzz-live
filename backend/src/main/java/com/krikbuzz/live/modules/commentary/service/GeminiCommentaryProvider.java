package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.ai.service.GeminiProviderException;
import com.krikbuzz.live.modules.ai.service.GeminiTextGenerationClient;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

@Component
public class GeminiCommentaryProvider implements CommentaryProvider {

    private static final Logger logger = LoggerFactory.getLogger(GeminiCommentaryProvider.class);
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);
    private static final Duration COOLDOWN_ON_429 = Duration.ofSeconds(30);

    private final GeminiTextGenerationClient textGenerationClient;
    private final boolean enabled;
    private final int maxPerMinute;
    private final Duration normalSpacing;
    private final Duration keyMomentSpacing;
    private final Clock clock;

    private final Deque<Instant> callTimestamps = new ArrayDeque<>();
    private Instant lastCallAt;
    private Instant cooldownUntil = Instant.EPOCH;

    @Autowired
    public GeminiCommentaryProvider(
            GeminiTextGenerationClient textGenerationClient,
            @Value("${app.ai.commentary.enabled:false}") boolean enabled,
            @Value("${app.ai.commentary.max-per-minute:8}") int maxPerMinute,
            @Value("${app.ai.commentary.min-interval-seconds:8}") long minIntervalSeconds
    ) {
        this(
                textGenerationClient,
                enabled,
                maxPerMinute,
                Duration.ofSeconds(Math.max(0, minIntervalSeconds)),
                Duration.ofSeconds(Math.max(0, Math.min(minIntervalSeconds, 4))),
                Clock.systemUTC()
        );
    }

    GeminiCommentaryProvider(
            GeminiTextGenerationClient textGenerationClient,
            boolean enabled,
            int maxPerMinute,
            Duration normalSpacing,
            Duration keyMomentSpacing,
            Clock clock
    ) {
        this.textGenerationClient = textGenerationClient;
        this.enabled = enabled;
        this.maxPerMinute = maxPerMinute;
        this.normalSpacing = normalSpacing;
        this.keyMomentSpacing = keyMomentSpacing;
        this.clock = clock;
    }

    @Override
    public Optional<String> generate(CommentaryContext context) {
        if (!enabled) {
            return Optional.empty();
        }
        if (!tryAcquireBudget(context.eventType() != CommentaryEventType.DELIVERY)) {
            return Optional.empty();
        }

        try {
            return textGenerationClient.generate(createPrompt(context), 0.3, 80);
        } catch (GeminiProviderException exception) {
            if (exception.getMessage() != null && exception.getMessage().contains("HTTP 429")) {
                pauseForRateLimit();
            }
            throw new CommentaryProviderException(
                    "Gemini commentary request failed: " + exception.getMessage(),
                    exception
            );
        }
    }

    private synchronized boolean tryAcquireBudget(boolean keyMoment) {
        Instant now = clock.instant();
        if (now.isBefore(cooldownUntil)) {
            return false;
        }
        Instant cutoff = now.minus(RATE_WINDOW);
        while (!callTimestamps.isEmpty() && !callTimestamps.peekFirst().isAfter(cutoff)) {
            callTimestamps.removeFirst();
        }
        if (maxPerMinute > 0 && callTimestamps.size() >= maxPerMinute) {
            return false;
        }
        Duration requiredSpacing = keyMoment ? keyMomentSpacing : normalSpacing;
        if (lastCallAt != null && Duration.between(lastCallAt, now).compareTo(requiredSpacing) < 0) {
            return false;
        }
        callTimestamps.addLast(now);
        lastCallAt = now;
        return true;
    }

    private synchronized void pauseForRateLimit() {
        Instant until = clock.instant().plus(COOLDOWN_ON_429);
        if (until.isAfter(cooldownUntil)) {
            cooldownUntil = until;
            logger.warn("Gemini commentary hit HTTP 429; pausing commentary AI calls for {}s "
                    + "to preserve quota for Ask the Match and moderation.", COOLDOWN_ON_429.toSeconds());
        }
    }

    private String createPrompt(CommentaryContext context) {
        return "Write one concise cricket commentary sentence, at most 20 words. "
                + "Use only the verified facts below. Do not add player names, scores, statistics, "
                + "events, predictions, or outcomes that are not explicitly present. "
                + "Return only the sentence.\nVerified facts: " + context.verifiedFacts();
    }
}
