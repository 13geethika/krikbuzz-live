package com.krikbuzz.live.modules.commentary.dto;

import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;

import java.time.Instant;

public record CommentaryResponse(
        Long id,
        String matchId,
        long deliverySeq,
        CommentaryEventType eventType,
        CommentarySource source,
        int innings,
        int overNumber,
        int ballNumber,
        String batsman,
        String bowler,
        String text,
        Instant createdAt
) {
}
