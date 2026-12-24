package com.krikbuzz.live.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GeminiCommentaryProvider implements CommentaryProvider {

    private final GeminiTextGenerationClient textGenerationClient;
    private final boolean enabled;

    public GeminiCommentaryProvider(
            GeminiTextGenerationClient textGenerationClient,
            @Value("${app.ai.commentary.enabled:false}") boolean enabled
    ) {
        this.textGenerationClient = textGenerationClient;
        this.enabled = enabled;
    }

    @Override
    public Optional<String> generate(CommentaryContext context) {
        if (!enabled) {
            return Optional.empty();
        }

        try {
            return textGenerationClient.generate(createPrompt(context), 0.3, 80);
        } catch (GeminiProviderException exception) {
            throw new CommentaryProviderException(
                    "Gemini commentary request failed: " + exception.getMessage(),
                    exception
            );
        }
    }

    private String createPrompt(CommentaryContext context) {
        return "Write one concise cricket commentary sentence, at most 20 words. "
                + "Use only the verified facts below. Do not add player names, scores, statistics, "
                + "events, predictions, or outcomes that are not explicitly present. "
                + "Return only the sentence.\nVerified facts: " + context.verifiedFacts();
    }
}
