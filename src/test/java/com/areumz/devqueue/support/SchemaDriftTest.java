package com.areumz.devqueue.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * 서버는 ddl-auto=update로 뜬다(local 프로필). 엔티티와 Flyway 칸 정의가 다르면
 * 시작할 때 Hibernate가 DB 칸을 몰래 바꾼다. 그 상황을 그대로 만들어 칸이 안 바뀌는지 본다.
 */
@IntegrationTest
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=update")
class SchemaDriftTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void contextSentenceColumnKeepsFlywayLengthWhenHibernateUpdates() {
        Integer length = jdbc.queryForObject("""
                SELECT CHARACTER_MAXIMUM_LENGTH FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vocabulary'
                  AND COLUMN_NAME = 'context_sentence'
                """, Integer.class);

        assertThat(length).isEqualTo(500);
    }
}
