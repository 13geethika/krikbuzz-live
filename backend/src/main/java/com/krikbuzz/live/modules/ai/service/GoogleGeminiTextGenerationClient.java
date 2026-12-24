package com.krikbuzz.live.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

@Component
public class GoogleGeminiTextGenerationClient implements GeminiTextGenerationClient {

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;

    public GoogleGeminiTextGenerationClient(
            ObjectMapper objectMapper,
            @Value("${app.ai.gemini.enabled:false}") boolean geminiEnabled,
            @Value("${app.ai.commentary.enabled:false}") boolean commentaryEnabled,
            @Value("${app.ai.moderation.enabled:false}") boolean moderationEnabled,
            @Value("${app.ai.gemini.api-key:}") String apiKey,
            @Value("${app.ai.gemini.model:gemini-3.5-flash-lite}") String model
    ) {
        this.objectMapper = objectMapper;
        this.enabled = geminiEnabled || commentaryEnabled || moderationEnabled;
        this.apiKey = apiKey;
        this.model = model;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Override
    public Optional<String> generate(String prompt, double temperature, int maxOutputTokens) {
        if (!enabled || apiKey.isBlank()) {
            return Optional.empty();
        }

        try {
            ObjectNode requestBody = objectMapper.createObjectNode();
            requestBody.putArray("contents")
                    .addObject()
                    .putArray("parts")
                    .addObject()
                    .put("text", prompt);
            ObjectNode generationConfig = requestBody.putObject("generationConfig")
                    .put("temperature", temperature)
                    .put("maxOutputTokens", maxOutputTokens);
            // These short, fact-based responses need the output budget for visible text.
            if (model.matches("gemini-2\\.5-flash(?:-\\d{3})?")) {
                generationConfig.putObject("thinkingConfig").put("thinkingBudget", 0);
            }

            HttpRequest request = HttpRequest.newBuilder(endpoint())
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new GeminiProviderException(formatHttpError(response.statusCode(), response.body()));
            }

            return Optional.of(extractText(objectMapper.readTree(response.body())));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new GeminiProviderException("Gemini request was interrupted.", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new GeminiProviderException("Gemini request failed.", exception);
        }
    }

    static String extractText(JsonNode response) {
        JsonNode candidate = response.path("candidates").path(0);
        String finishReason = candidate.path("finishReason").asText("UNKNOWN");
        if (!"STOP".equals(finishReason)) {
            throw new GeminiProviderException("Gemini did not finish normally (finishReason=" + finishReason + ").");
        }
        StringBuilder result = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false) && part.path("text").isTextual()) {
                result.append(part.path("text").asText());
            }
        }
        if (result.toString().isBlank()) {
            throw new GeminiProviderException("Gemini returned no visible text.");
        }
        return result.toString().strip();
    }

    private String formatHttpError(int statusCode, String body) {
        try {
            JsonNode error = objectMapper.readTree(body).path("error");
            String status = error.path("status").asText("");
            String message = error.path("message").asText("").replaceAll("\\s+", " ").strip();
            if (message.length() > 240) {
                message = message.substring(0, 237) + "...";
            }
            if (!status.isBlank() || !message.isBlank()) {
                return "Gemini returned HTTP " + statusCode
                        + (status.isBlank() ? "" : " (" + status + ")")
                        + (message.isBlank() ? "." : ": " + message);
            }
        } catch (IOException ignored) {
            // Fall through to status-only message.
        }
        return "Gemini returned HTTP " + statusCode + ".";
    }

    private URI endpoint() {
        if (!model.matches("[A-Za-z0-9._-]+")) {
            throw new GeminiProviderException("The configured Gemini model name is invalid.");
        }
        return URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent");
    }
}
