package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.MatchEventMessage;

import java.util.Optional;

@FunctionalInterface
public interface CommentaryContextLoader {

    Optional<CommentaryContext> load(MatchEventMessage event);
}
