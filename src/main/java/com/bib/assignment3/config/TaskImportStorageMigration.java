package com.bib.assignment3.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class TaskImportStorageMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public TaskImportStorageMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        String columnType = jdbcTemplate.queryForObject(
                "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'task_imports' "
                        + "AND COLUMN_NAME = 'workbook_data'",
                String.class);
        if (!"mediumblob".equalsIgnoreCase(columnType)) {
            jdbcTemplate.execute("ALTER TABLE task_imports MODIFY COLUMN workbook_data MEDIUMBLOB NOT NULL");
        }
    }
}
