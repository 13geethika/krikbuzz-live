package com.krikbuzz.live.service;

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
            @Value("${app.ai.gemini.model:gemini-2.5-flash}") String model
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
            if (temperature == 0.0 && model.startsWith("gemini-2.5")) {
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
                throw new GeminiProviderException("Gemini returned HTTP " + response.statusCode() + ".");
            }

            JsonNode candidate = objectMapper.readTree(response.body()).path("candidates").path(0);
            JsonNode text = candidate.path("content").path("parts").path(0).path("text");
            if (!text.isTextual() || text.asText().isBlank()) {
                String finishReason = candidate.path("finishReason").asText("UNKNOWN");
                throw new GeminiProviderException("Gemini returned no text (finishReason=" + finishReason + ").");
            }
            return Optional.of(text.asText().strip());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new GeminiProviderException("Gemini request was interrupted.", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new GeminiProviderException("Gemini request failed.", exception);
        }
    }

    private URI endpoint() {
        if (!model.matches("[A-Za-z0-9._-]+")) {
            throw new GeminiProviderException("The configured Gemini model name is invalid.");
        }
        return URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent");
    }
}
