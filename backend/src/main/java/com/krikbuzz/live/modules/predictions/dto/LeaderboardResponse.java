package com.krikbuzz.live.modules.predictions.dto;

import java.util.List;

public record LeaderboardResponse(String matchId, List<LeaderboardEntryResponse> entries) {
}
