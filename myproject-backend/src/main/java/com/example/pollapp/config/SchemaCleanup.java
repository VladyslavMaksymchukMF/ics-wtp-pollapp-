package com.example.pollapp.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// Drops legacy columns that ddl-auto=update cannot remove automatically.
// Each statement uses IF EXISTS so it is a no-op on a clean database.
@Component
public class SchemaCleanup implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public SchemaCleanup(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("ALTER TABLE questions DROP COLUMN IF EXISTS text");
    }
}