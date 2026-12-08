package com.backend.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

@Component
public class DatabaseSchemaMigrator implements CommandLineRunner {

    private final DataSource dataSource;

    public DatabaseSchemaMigrator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(String... args) {
        // Drop legacy global unique index on students.email and ensure existing app_users have a valid status
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            List<String> legacyIndexes = new ArrayList<>();
            try (ResultSet rs = stmt.executeQuery(
                    "SHOW INDEX FROM students WHERE Column_name = 'email' AND Non_unique = 0")) {
                while (rs.next()) {
                    String indexName = rs.getString("Key_name");
                    if (indexName != null && !"PRIMARY".equalsIgnoreCase(indexName)) {
                        legacyIndexes.add(indexName);
                    }
                }
            }
            for (String indexName : legacyIndexes) {
                stmt.execute("ALTER TABLE students DROP INDEX `" + indexName.replace("`", "") + "`");
            }
            try {
                stmt.executeUpdate(
                        "UPDATE app_users SET status = 'APPROVED' WHERE status IS NULL OR status = ''");
            } catch (Exception ignored) {
                // Safe no-op if app_users does not exist yet
            }
        } catch (Exception ignored) {
            // Safe no-op if index does not exist or database is unavailable during tests
        }
    }
}
