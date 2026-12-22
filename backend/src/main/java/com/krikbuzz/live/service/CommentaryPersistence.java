package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.CommentaryResponse;
import com.krikbuzz.live.entity.CommentarySource;

import java.util.Optional;

public interface CommentaryPersistence {

    boolean exists(CommentaryContext context);

    Optional<CommentaryResponse> saveIfAbsent(
            CommentaryContext context,
            String text,
            CommentarySource source
    );
}
