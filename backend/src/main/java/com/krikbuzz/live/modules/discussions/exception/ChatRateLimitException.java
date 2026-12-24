package com.krikbuzz.live.modules.discussions.exception;

public class ChatRateLimitException extends RuntimeException {

    private final long retryAfterSeconds;

    public ChatRateLimitException() {
        this(10);
    }

    public ChatRateLimitException(long retryAfterSeconds) {
        this(
                Math.max(1, retryAfterSeconds),
                "Chat rate limit exceeded (5 messages per 10 seconds). Wait "
                        + Math.max(1, retryAfterSeconds)
                        + (Math.max(1, retryAfterSeconds) == 1 ? " second" : " seconds")
                        + " before posting again."
        );
    }

    public ChatRateLimitException(long retryAfterSeconds, String message) {
        super(message);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
