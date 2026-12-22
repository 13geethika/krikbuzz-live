package com.krikbuzz.live.exception;

public class DiscussionMessageNotFoundException extends RuntimeException {

    public DiscussionMessageNotFoundException(long messageId) {
        super("Discussion message with ID '" + messageId + "' was not found for this match.");
    }
}
