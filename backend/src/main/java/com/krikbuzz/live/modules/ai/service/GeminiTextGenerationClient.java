package com.krikbuzz.live.modules.ai.service;

import java.util.Optional;

@FunctionalInterface
public interface GeminiTextGenerationClient {

    Optional<String> generate(String prompt, double temperature, int maxOutputTokens);
}
