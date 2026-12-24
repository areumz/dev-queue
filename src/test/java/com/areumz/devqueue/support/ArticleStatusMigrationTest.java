package com.areumz.devqueue.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.mysql.MySQLContainer;

// DDL은 MySQL에서 롤백되지 않아 @Transactional 대신 임시 스키마를 지운다
@IntegrationTest
class ArticleStatusMigrationTest {
    private static final String SCHEMA = "migration_scratch_a3";

    @Autowired
    MySQLContainer mysql;

    @BeforeEach
    void createSchema() throws SQLException {
        execute("", "CREATE DATABASE " + SCHEMA);
        flyway().target("8").load().migrate();
        execute(SCHEMA, "INSERT INTO `user` (id, email_verified) VALUES (1, 0)");
    }

    @AfterEach
    void dropSchema() throws SQLException {
        execute("", "DROP DATABASE IF EXISTS " + SCHEMA);
    }

    @Test
    void isReadMovesToStatus() throws SQLException {
        insertArticle(1, "1");
        insertArticle(2, "0");
        insertArticle(3, "NULL");

        flyway().load().migrate();

        assertThat(query("SELECT status FROM article WHERE id = 1")).isEqualTo("DONE");
        assertThat(query("SELECT status FROM article WHERE id = 2")).isEqualTo("WAITING");
        assertThat(query("SELECT status FROM article WHERE id = 3")).isEqualTo("WAITING");
    }

    @Test
    void createdAtCopiesEarliestSavedEventUnchanged() throws SQLException {
        insertArticle(1, "0");
        insertArticle(2, "0");
        insertEvent(1, "ARTICLE_SAVED", "2026-12-24 00:00:00.000000");
        insertEvent(1, "ARTICLE_SAVED", "2026-12-23 23:59:59.500000");

        flyway().load().migrate();

        assertThat(query("SELECT DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s.%f') FROM article WHERE id = 1"))
                .isEqualTo("2026-12-23 23:59:59.500000");
        assertThat(query("SELECT DATE_FORMAT(created_at, '%Y-%m-%d') FROM article WHERE id = 1"))
                .isEqualTo("2026-12-23");
        assertThat(query("SELECT created_at FROM article WHERE id = 2")).isNull();
    }

    @Test
    void completedAtCopiesLastMarkedReadForDoneOnly() throws SQLException {
        insertArticle(1, "1");
        insertArticle(2, "0");
        insertArticle(3, "1");
        insertEvent(1, "ARTICLE_MARKED_READ", "2026-12-20 10:00:00.000000");
        insertEvent(1, "ARTICLE_MARKED_READ", "2026-12-23 23:59:59.500000");
        insertEvent(2, "ARTICLE_MARKED_READ", "2026-12-21 10:00:00.000000");

        flyway().load().migrate();

        assertThat(query("SELECT DATE_FORMAT(completed_at, '%Y-%m-%d %H:%i:%s.%f') FROM article WHERE id = 1"))
                .isEqualTo("2026-12-23 23:59:59.500000");
        assertThat(query("SELECT completed_at FROM article WHERE id = 2")).isNull();
        assertThat(query("SELECT completed_at FROM article WHERE id = 3")).isNull();
    }

    @Test
    void isReadDefaultsToZeroForOldRowsAndNewRows() throws SQLException {
        insertArticle(1, "NULL");

        flyway().load().migrate();
        execute(SCHEMA, "INSERT INTO article (id, user_id, url, url_key) VALUES (2, 1, 'https://example.com/b',"
                + " 'example.com/b')");

        assertThat(query("SELECT is_read + 0 FROM article WHERE id = 1")).isEqualTo("0");
        assertThat(query("SELECT is_read + 0 FROM article WHERE id = 2")).isEqualTo("0");
    }

    private FluentConfiguration flyway() {
        return Flyway.configure()
                .dataSource(jdbcUrl(SCHEMA), "root", mysql.getPassword())
                .locations("classpath:db/migration");
    }

    private void insertArticle(long id, String isRead) throws SQLException {
        execute(SCHEMA, "INSERT INTO article (id, user_id, url, url_key, is_read) VALUES (" + id
                + ", 1, 'https://example.com/a" + id + "', 'example.com/a" + id + "', " + isRead + ")");
    }

    private void insertEvent(long articleId, String type, String at) throws SQLException {
        execute(SCHEMA, "INSERT INTO user_event (user_id, article_id, event_type, created_at) VALUES (1, "
                + articleId + ", '" + type + "', '" + at + "')");
    }

    private String query(String sql) throws SQLException {
        try (Connection c = connect(SCHEMA); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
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
