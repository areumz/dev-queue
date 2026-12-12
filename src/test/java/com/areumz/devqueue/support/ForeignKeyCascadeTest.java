package com.areumz.devqueue.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.EmailToken;
import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.EmailTokenRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ForeignKeyCascadeTest {

    private static final long MISSING_ID = 999_999L;

    @Autowired
    UserRepository users;

    @Autowired
    ArticleRepository articles;

    @Autowired
    VocabularyRepository vocabularies;

    @Autowired
    EmailTokenRepository tokens;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    EntityManager entityManager;

    private Long saveUser() {
        return users.save(new User("fk-user", "x", "fk-user", Role.BACKEND, null, null)).getId();
    }

    private Long saveArticle(Long userId) {
        Article article = new Article("제목", "https://example.com", Category.DEV_DOC, "memo");
        article.setUserId(userId);
        return articles.save(article).getId();
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    @Test
    void deletingAUserRemovesItsArticlesWordsAndTokens() {
        Long userId = saveUser();
        Long articleId = saveArticle(userId);
        vocabularies.save(new Vocabulary("word", "뜻", articleId));
        LocalDateTime now = LocalDateTime.now();
        tokens.save(new EmailToken(userId, EmailTokenType.VERIFY_EMAIL, "h".repeat(64), now.plusDays(1), now));
        entityManager.flush();

        jdbcTemplate.update("DELETE FROM `user` WHERE id = ?", userId);

        assertThat(count("article")).isZero();
        assertThat(count("vocabulary")).isZero();
        assertThat(count("email_token")).isZero();
    }

    @Test
    void deletingAnArticleRemovesItsWords() {
        Long articleId = saveArticle(saveUser());
        vocabularies.save(new Vocabulary("word", "뜻", articleId));
        entityManager.flush();

        jdbcTemplate.update("DELETE FROM article WHERE id = ?", articleId);

        assertThat(count("vocabulary")).isZero();
    }

    @Test
    void articleWithUnknownUserIsRejected() {
        assertThatThrownBy(() -> {
            saveArticle(MISSING_ID);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void vocabularyWithUnknownArticleIsRejected() {
        assertThatThrownBy(() -> {
            vocabularies.save(new Vocabulary("word", "뜻", MISSING_ID));
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tokenWithUnknownUserIsRejected() {
        LocalDateTime now = LocalDateTime.now();
        assertThatThrownBy(() -> {
            tokens.save(new EmailToken(MISSING_ID, EmailTokenType.VERIFY_EMAIL, "h".repeat(64), now.plusDays(1), now));
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }
}
