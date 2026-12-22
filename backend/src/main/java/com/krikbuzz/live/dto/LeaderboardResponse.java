package com.krikbuzz.live.dto;

import java.util.List;

public record LeaderboardResponse(String matchId, List<LeaderboardEntryResponse> entries) {
}
