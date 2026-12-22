package com.krikbuzz.live.service;

@FunctionalInterface
public interface AskMatchContextLoader {

    AskMatchContext load(String matchId);
}
