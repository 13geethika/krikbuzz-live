package com.krikbuzz.live.modules.commentary.service;

import java.util.Optional;

public interface CommentaryProvider {

    Optional<String> generate(CommentaryContext context);
}
