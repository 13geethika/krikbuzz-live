package com.krikbuzz.live.exception;

public class MatchNotFoundException extends RuntimeException {

    public MatchNotFoundException(String matchId) {
        super("Match '" + matchId + "' was not found.");
    }
}
