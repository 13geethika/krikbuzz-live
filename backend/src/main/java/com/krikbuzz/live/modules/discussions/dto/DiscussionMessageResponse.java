package com.krikbuzz.live.modules.discussions.dto;

import java.time.Instant;

public record DiscussionMessageResponse(
        long id,
        String matchId,
        String participantId,
        String displayName,
        String content,
        Long parentMessageId,
        String parentDisplayName,
        Instant createdAt
) {
}
