package com.krikbuzz.live.exception;

public class ChatRateLimitException extends RuntimeException {

    private final long retryAfterSeconds;

    public ChatRateLimitException() {
        this(10);
    }

    public ChatRateLimitException(long retryAfterSeconds) {
        super("Chat rate limit exceeded (5 messages per 10 seconds). Wait "
                + Math.max(1, retryAfterSeconds) + " seconds before posting again.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
