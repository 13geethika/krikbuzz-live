package com.krikbuzz.live.dto;

import java.util.List;

public record BallHistoryResponse(List<BallResponse> balls, long nextCursor, boolean hasMore) {
}
