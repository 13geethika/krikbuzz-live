package com.krikbuzz.live.modules.matches.exception;

public class MatchNotFoundException extends RuntimeException {

    public MatchNotFoundException(String matchId) {
        super("Match '" + matchId + "' was not found.");
    }
}
