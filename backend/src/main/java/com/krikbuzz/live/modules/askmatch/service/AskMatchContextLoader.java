package com.krikbuzz.live.modules.askmatch.service;

@FunctionalInterface
public interface AskMatchContextLoader {

    AskMatchContext load(String matchId);
}
