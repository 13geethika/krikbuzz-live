package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.AskMatchResponse;
import com.krikbuzz.live.dto.AskMatchSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AskMatchServiceTest {

    @Test
    void groundsGeminiAnswersInVerifiedScoreAndChaseFacts() {
        AtomicReference<String> capturedPrompt = new AtomicReference<>();
        GeminiTextGenerationClient client = (prompt, temperature, maxTokens) -> {
            capturedPrompt.set(prompt);
            return Optional.of("The required rate is 7.60 runs per over from 60 balls.");
        };
        AskMatchService service = new AskMatchService(
                matchId -> knownContext(),
                client,
                new AskMatchFallback()
        );

        AskMatchResponse response = service.ask("demo", "What is the required run rate?");

        assertEquals(AskMatchSource.GEMINI, response.source());
        assertTrue(response.answer().contains("7.60"));
        assertTrue(capturedPrompt.get().contains("current score: 75/3"));
        assertTrue(capturedPrompt.get().contains("runs required: 76"));
        assertTrue(capturedPrompt.get().contains("legal balls: 60"));
        assertTrue(capturedPrompt.get().contains("balls remaining: 60"));
        assertTrue(capturedPrompt.get().contains("10.2: 1 run"));
    }

    @Test
    void returnsVerifiedMatchSnapshotWhenGeminiFails() {
        AskMatchService service = new AskMatchService(
                matchId -> knownContext(),
                (prompt, temperature, maxTokens) -> {
                    throw new GeminiProviderException("provider unavailable");
                },
                new AskMatchFallback()
        );

        AskMatchResponse response = service.ask("demo", "What is the required run rate?");

        assertEquals(AskMatchSource.FALLBACK, response.source());
        assertTrue(response.answer().contains("75/3 after 10.0 overs"));
        assertTrue(response.answer().contains("76 runs are needed from 60 balls"));
        assertTrue(response.answer().contains("7.60 runs per over"));
    }

    @Test
    void answersSupportedQuestionsPreciselyWithoutGemini() {
        AskMatchFallback fallback = new AskMatchFallback();
        AskMatchContext context = knownContext();

        assertTrue(fallback.answer(context, "How many wickets remain?").contains("7 wickets remain"));
        assertTrue(fallback.answer(context, "What happened in the recent deliveries?")
                .contains("Innings 2, 10.2: 1 run"));
        assertTrue(fallback.answer(context, "What is the score?")
                .contains("Summit Strikers are 75/3 after 10.0 overs"));
        assertTrue(fallback.answer(context, "How many wickets have fallen?")
                .contains("3 wickets have fallen"));
        assertTrue(fallback.answer(context, "Will a wicket fall in the next over?")
                .contains("cannot predict whether a wicket will fall"));
    }

    @Test
    void answersUnavailableStatisticsExplicitlyWithoutCallingGemini() {
        AtomicReference<Boolean> providerCalled = new AtomicReference<>(false);
        AskMatchService service = new AskMatchService(
                matchId -> knownContext(),
                (prompt, temperature, maxTokens) -> {
                    providerCalled.set(true);
                    return Optional.empty();
                },
                new AskMatchFallback()
        );

        AskMatchResponse response = service.ask("demo", "Who is the top scorer?");

        assertEquals(AskMatchSource.FALLBACK, response.source());
        assertTrue(response.answer().contains("player and innings statistics"));
        assertFalse(providerCalled.get());
    }

    private AskMatchContext knownContext() {
        return new AskMatchContext(
                "Harbor Hawks vs Summit Strikers",
                "LIVE",
                null,
                2,
                "Summit Strikers",
                "Harbor Hawks",
                75,
                3,
                7,
                60,
                "10.0",
                20,
                new BigDecimal("7.50"),
                151,
                76,
                60,
                "10.0",
                new BigDecimal("7.60"),
                List.of(
                        new AskMatchContext.InningsFact(1, "Harbor Hawks", 150, 8, "20.0", true, null),
                        new AskMatchContext.InningsFact(2, "Summit Strikers", 75, 3, "10.0", false, null)
                ),
                List.of(new AskMatchContext.DeliveryFact(
                        62, 2, 10, 2, "Oliver Bennett", "Arjun Nair", 1, 0, 1, false
                ))
        );
    }
}
