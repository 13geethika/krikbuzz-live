package com.krikbuzz.live.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles({"prod", "mysql-it"})
class MySqlFlywayMigrationIT {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void appliesAndValidatesAllProductionMigrationsAndForeignKeys() {
        flyway.validate();

        List<String> appliedVersions = Arrays.stream(flyway.info().applied())
                .map(MigrationInfo::getVersion)
                .map(version -> version.getVersion())
                .toList();
        assertEquals(List.of("1", "2", "3", "4", "5", "6", "7", "8"), appliedVersions);

        Integer migratedTables = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_type = 'BASE TABLE'
                  AND table_name IN (
                    'cricket_matches',
                    'ball_deliveries',
                    'match_innings',
                    'match_commentary',
                    'fan_participants',
                    'match_predictions',
                    'match_leaderboard_entries',
                    'match_discussion_messages'
                  )
                """, Integer.class);
        assertEquals(8, migratedTables);

        Integer discussionForeignKeys = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.key_column_usage
                WHERE table_schema = DATABASE()
                  AND table_name = 'match_discussion_messages'
                  AND referenced_table_name IS NOT NULL
                """, Integer.class);
        assertEquals(3, discussionForeignKeys);

        List<String> inningsIndexColumns = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.statistics
                WHERE table_schema = DATABASE()
                  AND table_name = 'match_innings'
                  AND index_name = 'uk_match_innings_cycle_number'
                  AND non_unique = 0
                ORDER BY seq_in_index
                """, String.class);
        assertEquals(List.of("match_id", "cycle_number", "innings_number"), inningsIndexColumns);

        List<String> predictionIndexColumns = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.statistics
                WHERE table_schema = DATABASE()
                  AND table_name = 'match_predictions'
                  AND index_name = 'uk_match_prediction_window'
                  AND non_unique = 0
                ORDER BY seq_in_index
                """, String.class);
        assertEquals(List.of("match_id", "cycle_number", "innings_number", "over_number", "participant_id"),
                predictionIndexColumns);

        Integer matchForeignKeys = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.key_column_usage
                WHERE table_schema = DATABASE()
                  AND referenced_table_name = 'cricket_matches'
                  AND table_name IN ('match_innings', 'match_predictions')
                """, Integer.class);
        assertEquals(2, matchForeignKeys);
    }
}
