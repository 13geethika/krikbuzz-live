package com.krikbuzz.live.modules.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoogleGeminiTextGenerationClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void combinesVisibleTextPartsAndOmitsThoughts() throws Exception {
        var response = mapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[
                  {"thought":true,"text":"internal"},
                  {"text":"A boundary"}, {"text":" for four."}
                ]}}]}
                """);
        assertEquals("A boundary for four.", GoogleGeminiTextGenerationClient.extractText(response));
    }

    @Test
    void rejectsTruncatedOrMissingResponses() throws Exception {
        var truncated = mapper.readTree("""
                {"candidates":[{"finishReason":"MAX_TOKENS","content":{"parts":[{"text":"Partial"}]}}]}
                """);
        var missing = mapper.readTree("{}");
        assertThrows(GeminiProviderException.class, () -> GoogleGeminiTextGenerationClient.extractText(truncated));
        assertThrows(GeminiProviderException.class, () -> GoogleGeminiTextGenerationClient.extractText(missing));
    }

    @Test
    void rejectsThoughtOnlyResponses() throws Exception {
        var response = mapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[{"thought":true,"text":"internal"}]}}]}
                """);
        assertThrows(GeminiProviderException.class, () -> GoogleGeminiTextGenerationClient.extractText(response));
    }
}
