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
        assertEquals(List.of("1", "2", "3", "4", "5", "6"), appliedVersions);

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
    }
}
