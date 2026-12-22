package com.krikbuzz.live.exception;

public class ModeratedChatException extends RuntimeException {

    public ModeratedChatException() {
        super("This message was blocked by the chat moderation policy.");
    }
}
