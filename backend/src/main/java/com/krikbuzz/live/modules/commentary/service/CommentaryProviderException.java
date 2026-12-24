package com.krikbuzz.live.modules.commentary.service;

public class CommentaryProviderException extends RuntimeException {

    public CommentaryProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public CommentaryProviderException(String message) {
        super(message);
    }
}
