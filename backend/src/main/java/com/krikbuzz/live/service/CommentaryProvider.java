package com.krikbuzz.live.service;

import java.util.Optional;

public interface CommentaryProvider {

    Optional<String> generate(CommentaryContext context);
}
