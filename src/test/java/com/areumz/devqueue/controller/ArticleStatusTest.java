package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.ReadStatus;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.jpa.SpringDataJpaUserEventRepository;
import com.areumz.devqueue.service.ArticleService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ArticleStatusTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    ArticleRepository articleRepository;
    @Autowired
    ArticleService articleService;
    @Autowired
    SpringDataJpaUserEventRepository eventRepository;

    User alice;
    User bob;
    Article article;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
        article = new Article("t", "https://example.com/a", Category.AI, "");
        article.setUserId(alice.getId());
        article = articleRepository.save(article);
    }

    @Test
    void thymeleafToggleCompletesAndFillsCompletedAt() throws Exception {
        toggle();
        Article after = articleRepository.findById(article.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(ReadStatus.DONE);
        assertThat(after.getCompletedAt()).isNotNull();

        toggle();
        after = articleRepository.findById(article.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(ReadStatus.WAITING);
        assertThat(after.getCompletedAt()).isNull();
        assertThat(types()).containsExactly(UserEventType.ARTICLE_MARKED_READ, UserEventType.ARTICLE_MARKED_UNREAD);
    }

    @Test
    void changeStatusToSameStateDoesNothing() {
        articleService.changeStatus(article.getId(), alice.getId(), ReadStatus.DONE);
        var first = article.getCompletedAt();
        assertThat(first).isNotNull();

        articleService.changeStatus(article.getId(), alice.getId(), ReadStatus.DONE);

        assertThat(article.getCompletedAt()).isEqualTo(first);
        assertThat(types()).containsExactly(UserEventType.ARTICLE_MARKED_READ);
    }

    @Test
    void leavingDoneClearsCompletedAtAndInProgressRecordsItsEvent() {
        articleService.changeStatus(article.getId(), alice.getId(), ReadStatus.DONE);
        articleService.changeStatus(article.getId(), alice.getId(), ReadStatus.IN_PROGRESS);

        assertThat(article.getStatus()).isEqualTo(ReadStatus.IN_PROGRESS);
        assertThat(article.getCompletedAt()).isNull();
        assertThat(types()).containsExactly(UserEventType.ARTICLE_MARKED_READ,
                UserEventType.ARTICLE_MARKED_IN_PROGRESS);
    }

    @Test
    void changeStatusOfOthersArticleIs404() {
        assertThatThrownBy(() -> articleService.changeStatus(article.getId(), bob.getId(), ReadStatus.DONE))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(article.getStatus()).isEqualTo(ReadStatus.WAITING);
        assertThat(types()).isEmpty();
    }

    @Test
    void createStampsCreatedAtInSeoulSameDayAsSavedEvent() {
        Article created = articleService.create(alice.getId(), "n", "https://example.com/new", Category.AI, "");

        UserEvent saved = eventRepository.findByUserIdOrderByIdAsc(alice.getId()).get(0);
        assertThat(created.getCreatedAt()).isNotNull();
        assertThat(created.getCreatedAt().toLocalDate()).isEqualTo(saved.getCreatedAt().toLocalDate());
        assertThat(Duration.between(created.getCreatedAt(), saved.getCreatedAt()).abs())
                .isLessThan(Duration.ofSeconds(5));
    }

    private void toggle() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/read")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    private List<UserEventType> types() {
        return eventRepository.findByUserIdOrderByIdAsc(alice.getId()).stream()
                .map(UserEvent::getEventType).toList();
    }
}
