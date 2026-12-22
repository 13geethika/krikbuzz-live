package com.krikbuzz.live.service;

public class GeminiProviderException extends RuntimeException {

    public GeminiProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public GeminiProviderException(String message) {
        super(message);
    }
}
