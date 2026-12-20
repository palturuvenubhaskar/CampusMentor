package com.ccmms.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class FlywayMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void baselineMigrationApplied() {
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = true",
                Integer.class);
        String baseline = jdbcTemplate.queryForObject(
                "SELECT value FROM app_metadata WHERE key = 'schema_baseline'",
                String.class);

        assertThat(applied).isEqualTo(1);
        assertThat(baseline).isEqualTo("phase-0");
    }
}
