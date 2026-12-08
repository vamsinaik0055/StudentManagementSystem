package com.backend.config;

import com.backend.security.AuthTokenService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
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
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            // Drop legacy global unique index on students.email so separate accounts work cleanly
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

            // Ensure existing users have a valid status and primary admin account has full ADMIN + APPROVED access
            try {
                stmt.executeUpdate(
                        "UPDATE app_users SET status = 'APPROVED' WHERE status IS NULL OR status = ''");
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE app_users SET role = 'ADMIN', status = 'APPROVED' WHERE LOWER(username) = LOWER(?)")) {
                    ps.setString(1, AuthTokenService.PRIMARY_ADMIN_USERNAME);
                    ps.executeUpdate();
                }
            } catch (Exception ignored) {
                // Safe no-op if app_users does not exist yet
            }
        } catch (Exception ignored) {
            // Safe no-op if index does not exist or database is unavailable during tests
        }
    }
}
