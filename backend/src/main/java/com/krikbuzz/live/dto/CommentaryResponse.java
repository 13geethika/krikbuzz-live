package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.CommentaryEventType;
import com.krikbuzz.live.entity.CommentarySource;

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
