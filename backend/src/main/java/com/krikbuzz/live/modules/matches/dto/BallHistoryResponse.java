package com.krikbuzz.live.modules.matches.dto;

import java.util.List;

public record BallHistoryResponse(List<BallResponse> balls, long nextCursor, boolean hasMore) {
}
