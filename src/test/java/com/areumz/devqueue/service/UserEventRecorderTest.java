package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.repository.jpa.SpringDataJpaUserEventRepository;
import com.areumz.devqueue.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class UserEventRecorderTest {

    @Autowired
    UserEventRecorder recorder;

    @Autowired
    SpringDataJpaUserEventRepository events;

    @Autowired
    UserRepository users;

    @Autowired
    ArticleRepository articles;

    @Autowired
    VocabularyRepository vocabularies;

    @Autowired
    ArticleService articleService;

    @Autowired
    UserService userService;

    @Autowired
    EntityManager entityManager;

    private Long saveUser() {
        return users.save(new User("event-user", null, "event-user", Role.BACKEND, null, null)).getId();
    }

    private Long saveArticle(Long userId) {
        Article article = new Article("제목", "https://example.com", Category.DEV_DOC, "memo");
        article.setUserId(userId);
        return articles.save(article).getId();
    }

    @Test
    void recordStoresOneRowWithTypeAndTime() {
        Long userId = saveUser();
        Long articleId = saveArticle(userId);

        recorder.record(userId, articleId, UserEventType.ARTICLE_SAVED);

        List<UserEvent> found = events.findByUserIdOrderByIdAsc(userId);
        assertThat(found).hasSize(1);
        assertThat(found.get(0).getEventType()).isEqualTo(UserEventType.ARTICLE_SAVED);
        assertThat(found.get(0).getArticleId()).isEqualTo(articleId);
        assertThat(found.get(0).getCreatedAt()).isNotNull();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void recordOutsideATransactionFails() {
        assertThatThrownBy(() -> recorder.record(1L, 1L, UserEventType.ARTICLE_SAVED))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void deletingAnArticleKeepsItsEvents() {
        Long userId = saveUser();
        Long articleId = saveArticle(userId);
        vocabularies.save(new Vocabulary("word", "뜻", articleId));
        recorder.record(userId, articleId, UserEventType.ARTICLE_SAVED);

        articleService.deleteArticle(articleId, userId);
        entityManager.flush();

        assertThat(events.findByUserIdOrderByIdAsc(userId)).extracting(UserEvent::getEventType)
                .containsExactly(UserEventType.ARTICLE_SAVED, UserEventType.ARTICLE_DELETED);
        assertThat(vocabularies.findByArticleId(articleId)).isEmpty();
    }

    @Test
    void deletingAUserRemovesItsEvents() {
        Long userId = saveUser();
        Long articleId = saveArticle(userId);
        recorder.record(userId, articleId, UserEventType.ARTICLE_SAVED);

        userService.withdraw(userId, null, "탈퇴합니다");
        entityManager.flush();   // 자동 flush는 user_event를 건드리지 않는 쿼리라 DELETE를 보내지 않는다
        entityManager.clear();

        assertThat(events.findByUserIdOrderByIdAsc(userId)).isEmpty();
    }
}
