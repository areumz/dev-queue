package com.areumz.devqueue.service;

import static com.areumz.devqueue.domain.Category.AI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ArticleDuplicateTest {

    static final String MESSAGE = "이미 내 큐에 있는 링크예요";

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    ArticleService articleService;

    User alice;
    User bob;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
    }

    @Test
    void sameKeyIsRejectedWithExistingId() {
        Article first = articleService.create(alice.getId(), "t",
                "https://www.example.com/a/?utm_source=x", AI, "");
        DuplicateArticleException e = catchThrowableOfType(DuplicateArticleException.class,
                () -> articleService.create(alice.getId(), "t2", "http://example.com/a", AI, ""));
        assertThat(e.getArticleId()).isEqualTo(first.getId());
    }

    @Test
    void otherUserMaySaveTheSameUrl() {
        articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        assertThat(articleService.create(bob.getId(), "t", "https://example.com/a", AI, "").getId()).isNotNull();
    }

    @Test
    void pathCaseDifferenceIsNotDuplicate() {
        articleService.create(alice.getId(), "t", "https://example.com/A", AI, "");
        articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        assertThat(articleService.findMyArticles(alice.getId(), null)).hasSize(2);
    }

    @Test
    void updateToAnotherArticlesKeyIsRejected() {
        Article first = articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        Article second = articleService.create(alice.getId(), "t", "https://example.com/b", AI, "");
        DuplicateArticleException e = catchThrowableOfType(DuplicateArticleException.class,
                () -> articleService.updateArticle(second.getId(), alice.getId(), "t",
                        "http://www.example.com/a", AI));
        assertThat(e.getArticleId()).isEqualTo(first.getId());
        assertThat(second.getUrl()).isEqualTo("https://example.com/b");
    }

    @Test
    void updateKeepingOwnKeyPasses() {
        Article article = articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        articleService.updateArticle(article.getId(), alice.getId(), "t", "https://example.com/a?utm_source=x", AI);
        assertThat(articleService.findMyArticle(article.getId(), alice.getId()).getUrl())
                .isEqualTo("https://example.com/a?utm_source=x");
    }

    @Test
    void findMyByUrlFindsOnlyMine() {
        Article article = articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        assertThat(articleService.findMyByUrl(alice.getId(), "http://www.example.com/a/"))
                .map(Article::getId).contains(article.getId());
        assertThat(articleService.findMyByUrl(bob.getId(), "https://example.com/a")).isEmpty();
        assertThatThrownBy(() -> articleService.findMyByUrl(alice.getId(), "ftp://example.com"))
                .isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void onlyTheUrlKeyConstraintBecomesDuplicate() {
        ArticleRepository repository = mock(ArticleRepository.class);
        UserEventRecorder recorder = mock(UserEventRecorder.class);
        ArticleService service = new ArticleService(repository, mock(VocabularyRepository.class), recorder,
                Clock.systemDefaultZone());
        DataIntegrityViolationException other = new DataIntegrityViolationException("fk_article_user");
        when(repository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("x",
                        new RuntimeException("for key 'article.uk_article_user_url_key'")))
                .thenThrow(other);

        assertThatThrownBy(() -> service.create(1L, "t", "https://example.com", AI, ""))
                .isInstanceOf(DuplicateArticleException.class);
        assertThatThrownBy(() -> service.create(1L, "t", "https://example.com", AI, "")).isSameAs(other);
        verifyNoInteractions(recorder);
    }

    @Test
    void htmlCreateShowsDuplicateMessage() throws Exception {
        articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        mockMvc.perform(post("/articles/new").with(TestAuth.loginAs(alice)).with(csrf())
                        .param("title", "내 제목").param("url", "https://example.com/a")
                        .param("category", "ETC").param("memo", "내 메모"))
                .andExpect(status().isOk())
                .andExpect(view().name("createArticleForm"))
                .andExpect(model().attribute("error", MESSAGE))
                .andExpect(model().attribute("title", "내 제목"))
                .andExpect(model().attribute("url", "https://example.com/a"))
                .andExpect(model().attribute("category", Category.ETC))
                .andExpect(model().attribute("memo", "내 메모"));
    }

    @Test
    void htmlEditShowsDuplicateMessage() throws Exception {
        articleService.create(alice.getId(), "t", "https://example.com/a", AI, "");
        Article second = articleService.create(alice.getId(), "t", "https://example.com/b", AI, "");
        mockMvc.perform(post("/articles/" + second.getId() + "/edit").with(TestAuth.loginAs(alice)).with(csrf())
                        .param("title", "t").param("url", "https://example.com/a").param("category", "AI"))
                .andExpect(status().isOk())
                .andExpect(view().name("editArticleForm"))
                .andExpect(model().attribute("error", MESSAGE));
    }
}
