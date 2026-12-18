package com.areumz.devqueue.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.exception.InvalidUrlException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.mysql.MySQLContainer;

// DDL은 MySQL에서 롤백되지 않아 @Transactional 대신 임시 스키마를 지운다
@IntegrationTest
class MigrationBackfillTest {
    private static final String SCHEMA = "migration_scratch";

    @Autowired
    MySQLContainer mysql;

    @BeforeEach
    void createSchema() throws SQLException {
        execute("", "CREATE DATABASE " + SCHEMA);
        flyway().target("6").load().migrate();
        execute(SCHEMA, "INSERT INTO `user` (id, email_verified) VALUES (1, 0)");
    }

    @AfterEach
    void dropSchema() throws SQLException {
        execute("", "DROP DATABASE IF EXISTS " + SCHEMA);
    }

    @Test
    void backfillsExistingRowsThenEnforcesUniqueness() throws SQLException {
        insertUrl("https://www.Example.com/a/?utm_source=x");
        insertUrl("https://example.org/b");

        flyway().load().migrate();

        List<String> keys = new ArrayList<>();
        try (Connection c = connect(SCHEMA);
                Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("SELECT url_key FROM article ORDER BY id")) {
            while (rs.next()) {
                keys.add(rs.getString(1));
            }
        }
        assertThat(keys).containsExactly("example.com/a", "example.org/b");

        assertThatThrownBy(() -> insertKey("example.com/a"))
                .isInstanceOf(SQLIntegrityConstraintViolationException.class);
        insertKey("example.com/A");
    }

    @Test
    void backfillStopsOnUnnormalizableUrl() throws SQLException {
        insertUrl("not a url");

        assertThatThrownBy(() -> flyway().load().migrate())
                .isInstanceOf(FlywayException.class)
                .hasRootCauseInstanceOf(InvalidUrlException.class);
    }

    private FluentConfiguration flyway() {
        return Flyway.configure()
                .dataSource(jdbcUrl(SCHEMA), "root", mysql.getPassword())
                .locations("classpath:db/migration");
    }

    private void insertUrl(String url) throws SQLException {
        execute(SCHEMA, "INSERT INTO article (user_id, url) VALUES (1, '" + url + "')");
    }

    private void insertKey(String key) throws SQLException {
        execute(SCHEMA, "INSERT INTO article (user_id, url_key) VALUES (1, '" + key + "')");
    }

    private void execute(String schema, String sql) throws SQLException {
        try (Connection c = connect(schema); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private Connection connect(String schema) throws SQLException {
        return DriverManager.getConnection(jdbcUrl(schema), "root", mysql.getPassword());
    }

    private String jdbcUrl(String schema) {
        return "jdbc:mysql://" + mysql.getHost() + ":" + mysql.getMappedPort(MySQLContainer.MYSQL_PORT)
                + "/" + schema + "?allowPublicKeyRetrieval=true&useSSL=false";
    }
}
