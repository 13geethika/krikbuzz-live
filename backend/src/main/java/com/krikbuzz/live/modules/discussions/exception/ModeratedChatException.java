package com.krikbuzz.live.modules.discussions.exception;

public class ModeratedChatException extends RuntimeException {

    public ModeratedChatException() {
        super("This message was blocked by the chat moderation policy.");
    }
}
