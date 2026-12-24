package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CommentaryGenerationService {

    private static final Logger logger = LoggerFactory.getLogger(CommentaryGenerationService.class);
    private static final Pattern NUMBER = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");

    private final CommentaryContextLoader contextLoader;
    private final CommentaryPersistence persistence;
    private final CommentaryProvider provider;
    private final DeterministicCommentaryFallback fallback;
    private final ConcurrentMap<String, Boolean> inFlight = new ConcurrentHashMap<>();

    public CommentaryGenerationService(
            CommentaryContextLoader contextLoader,
            CommentaryPersistence persistence,
            CommentaryProvider provider,
            DeterministicCommentaryFallback fallback
    ) {
        this.contextLoader = contextLoader;
        this.persistence = persistence;
        this.provider = provider;
        this.fallback = fallback;
    }

    public void generateFor(MatchEventMessage event) {
        Optional<CommentaryContext> contextResult = contextLoader.load(event);
        if (contextResult.isEmpty()) {
            return;
        }

        CommentaryContext context = contextResult.get();
        String key = context.matchId() + ":" + context.deliverySeq() + ":" + context.eventType();
        if (inFlight.putIfAbsent(key, Boolean.TRUE) != null) {
            return;
        }

        try {
            if (persistence.exists(context)) {
                return;
            }
            GeneratedCommentary generated = generateText(context);
            persistence.saveIfAbsent(context, generated.text(), generated.source());
        } finally {
            inFlight.remove(key);
        }
    }

    private GeneratedCommentary generateText(CommentaryContext context) {
        try {
            Optional<String> generated = provider.generate(context);
            if (generated.isPresent()) {
                String text = generated.get().strip();
                if (!text.isBlank() && containsOnlyVerifiedNumbers(text, context)) {
                    String boundedText = text.length() <= 400 ? text : text.substring(0, 397) + "...";
                    return new GeneratedCommentary(boundedText, CommentarySource.GEMINI);
                }
                logger.warn("Commentary provider output rejected by numeric/content guardrail for match {} delivery {}.",
                        context.matchId(), context.deliverySeq());
            }
        } catch (CommentaryProviderException exception) {
            logger.warn("Commentary provider failed for match {} delivery {}: {}",
                    context.matchId(), context.deliverySeq(), exception.getMessage());
        }
        return new GeneratedCommentary(fallback.generate(context), CommentarySource.FALLBACK);
    }

    private boolean containsOnlyVerifiedNumbers(String text, CommentaryContext context) {
        Set<String> verifiedNumbers = new HashSet<>();
        Matcher verifiedMatcher = NUMBER.matcher(context.verifiedFacts());
        while (verifiedMatcher.find()) {
            verifiedNumbers.add(verifiedMatcher.group());
        }

        Matcher generatedMatcher = NUMBER.matcher(text);
        while (generatedMatcher.find()) {
            if (!verifiedNumbers.contains(generatedMatcher.group())) {
                return false;
            }
        }
        return true;
    }

    private record GeneratedCommentary(String text, CommentarySource source) {
    }
}
