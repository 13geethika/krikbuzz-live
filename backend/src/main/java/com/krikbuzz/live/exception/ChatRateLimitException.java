package com.krikbuzz.live.exception;

public class ChatRateLimitException extends RuntimeException {

    public ChatRateLimitException() {
        super("Chat rate limit exceeded. Wait before posting again.");
    }
}
