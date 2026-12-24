package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;

import java.util.Optional;

public interface CommentaryPersistence {

    boolean exists(CommentaryContext context);

    Optional<CommentaryResponse> saveIfAbsent(
            CommentaryContext context,
            String text,
            CommentarySource source
    );
}
