package com.krikbuzz.live.dto;

import java.util.List;

public record DiscussionPageResponse(
        List<DiscussionMessageResponse> messages,
        Long nextCursor,
        boolean hasMore
) {
}
