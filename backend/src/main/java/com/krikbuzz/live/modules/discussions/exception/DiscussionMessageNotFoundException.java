package com.krikbuzz.live.modules.discussions.exception;

public class DiscussionMessageNotFoundException extends RuntimeException {

    public DiscussionMessageNotFoundException(long messageId) {
        super("Discussion message with ID '" + messageId + "' was not found for this match.");
    }
}
