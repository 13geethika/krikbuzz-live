package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;

import java.util.Optional;

@FunctionalInterface
public interface CommentaryContextLoader {

    Optional<CommentaryContext> load(MatchEventMessage event);
}
