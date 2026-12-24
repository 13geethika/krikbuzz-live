package com.krikbuzz.live.common;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Clears the shared in-memory test database in foreign-key order. */
public abstract class MatchIntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearMatchTestData() {
        jdbc.update("DELETE FROM match_discussion_messages");
        jdbc.update("DELETE FROM match_leaderboard_entries");
        jdbc.update("DELETE FROM match_predictions");
        jdbc.update("DELETE FROM app_users");
        jdbc.update("DELETE FROM fan_participants");
        jdbc.update("DELETE FROM match_commentary");
        jdbc.update("DELETE FROM ball_deliveries");
        jdbc.update("DELETE FROM match_innings");
        jdbc.update("DELETE FROM cricket_matches");
    }
}
