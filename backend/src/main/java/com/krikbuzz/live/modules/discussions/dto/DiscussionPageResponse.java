package com.krikbuzz.live.modules.discussions.dto;

import java.util.List;

public record DiscussionPageResponse(
        List<DiscussionMessageResponse> messages,
        Long nextCursor,
        boolean hasMore
) {
}
