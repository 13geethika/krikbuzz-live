package com.krikbuzz.live.modules.askmatch.service;

import com.krikbuzz.live.modules.ai.service.GeminiProviderException;
import com.krikbuzz.live.modules.ai.service.GeminiTextGenerationClient;
import com.krikbuzz.live.modules.askmatch.dto.AskMatchResponse;
import com.krikbuzz.live.modules.askmatch.dto.AskMatchSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertTrue(capturedPrompt.get().contains("Aarav Mehta 42"));
    }

    @Test
    void rejectsGeminiAnswerWithUnverifiedNumbersAndFallsBack() {
        AskMatchService service = new AskMatchService(
                matchId -> knownContext(),
                (prompt, temperature, maxTokens) -> Optional.of("Oliver Bennett scored 99 runs off 40 balls."),
                new AskMatchFallback()
        );

        AskMatchResponse response = service.ask("demo", "Who is the top scorer?");

        assertEquals(AskMatchSource.FALLBACK, response.source());
        assertTrue(response.answer().contains("Oliver Bennett"));
        assertTrue(response.answer().contains("31 runs"));
        assertTrue(response.answer().contains("extras excluded"));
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
    void answersTopScorerWithInningsScopeTiesAndMissingData() {
        AskMatchFallback fallback = new AskMatchFallback();
        AskMatchContext context = knownContext();

        String currentTop = fallback.answer(context, "Who is the top scorer?");
        assertTrue(currentTop.contains("innings 2"));
        assertTrue(currentTop.contains("cycle 2"));
        assertTrue(currentTop.contains("Oliver Bennett"));
        assertTrue(currentTop.contains("31 runs"));

        String firstInningsTop = fallback.answer(context, "Who is the top scorer in innings 1?");
        assertTrue(firstInningsTop.contains("innings 1"));
        assertTrue(firstInningsTop.contains("Aarav Mehta"));
        assertTrue(firstInningsTop.contains("42 runs"));

        AskMatchContext tiedContext = contextWithBatters(List.of(
                new AskMatchContext.BatterScoreFact(2, "Kabir Verma", 25),
                new AskMatchContext.BatterScoreFact(2, "Oliver Bennett", 25),
                new AskMatchContext.BatterScoreFact(2, "Aarav Mehta", 10)
        ));
        String tied = fallback.answer(tiedContext, "Who is the leading scorer?");
        assertTrue(tied.contains("tie"));
        assertTrue(tied.contains("Kabir Verma"));
        assertTrue(tied.contains("Oliver Bennett"));
        assertTrue(tied.contains("25 runs"));

        AskMatchContext zeroBatRuns = contextWithBatters(List.of(
                new AskMatchContext.BatterScoreFact(2, "Oliver Bennett", 0)
        ));
        assertTrue(fallback.answer(zeroBatRuns, "Who is the top scorer?")
                .contains("No runs off the bat have been scored yet"));

        AskMatchContext noDeliveries = contextWithBatters(List.of());
        assertTrue(fallback.answer(noDeliveries, "Who is the top scorer?")
                .contains("No deliveries have been recorded yet"));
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
    void refusesUnsupportedStatisticsRegardlessOfCaseWithoutCallingGemini() {
        AtomicReference<Boolean> providerCalled = new AtomicReference<>(false);
        AskMatchService service = new AskMatchService(
                matchId -> knownContext(),
                (prompt, temperature, maxTokens) -> {
                    providerCalled.set(true);
                    return Optional.empty();
                },
                new AskMatchFallback()
        );

        AskMatchResponse venue = service.ask("demo", "What is the VENUE?");
        assertEquals(AskMatchSource.FALLBACK, venue.source());
        assertTrue(venue.answer().contains("venue"));
        assertFalse(providerCalled.get());

        AskMatchResponse strikeRate = service.ask("demo", "What is Oliver's strike rate?");
        assertEquals(AskMatchSource.FALLBACK, strikeRate.source());
        assertTrue(strikeRate.answer().contains("unavailable"));
        assertFalse(providerCalled.get());
    }

    private AskMatchContext knownContext() {
        return contextWithBatters(List.of(
                new AskMatchContext.BatterScoreFact(1, "Aarav Mehta", 42),
                new AskMatchContext.BatterScoreFact(1, "Dev Nair", 18),
                new AskMatchContext.BatterScoreFact(2, "Oliver Bennett", 31),
                new AskMatchContext.BatterScoreFact(2, "Liam Carter", 24)
        ));
    }

    private AskMatchContext contextWithBatters(List<AskMatchContext.BatterScoreFact> batterScores) {
        return new AskMatchContext(
                "Harbor Hawks vs Summit Strikers",
                "LIVE",
                null,
                2,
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
                )),
                batterScores
        );
    }
}
