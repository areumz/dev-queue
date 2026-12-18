package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.areumz.devqueue.support.TestAuth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class UserEventRecordingTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    @Autowired
    SpringDataJpaUserEventRepository eventRepository;

    User alice;
    Article article;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        article = saveArticle(alice);
    }

    @Test
    void savingAnArticleRecordsArticleSaved() throws Exception {
        mockMvc.perform(post("/articles/new").with(TestAuth.loginAs(alice)).with(csrf())
                .param("title", "t").param("url", "https://example.com/new")
                .param("category", "AI").param("memo", "m"))
                .andExpect(status().is3xxRedirection());

        Article saved = articleRepository.findByUserId(alice.getId()).stream()
                .filter(a -> !a.getId().equals(article.getId())).findFirst().orElseThrow();
        assertEvents(alice, UserEventType.ARTICLE_SAVED, saved.getId());
    }

    @Test
    void openingDetailRecordsArticleViewed() throws Exception {
        mockMvc.perform(get("/articles/" + article.getId()).with(TestAuth.loginAs(alice)))
                .andExpect(status().isOk());

        assertEvents(alice, UserEventType.ARTICLE_VIEWED, article.getId());
    }

    @Test
    void togglingReadTwiceRecordsMarkedReadThenMarkedUnread() throws Exception {
        toggleRead();
        toggleRead();

        assertEvents(alice, UserEventType.ARTICLE_MARKED_READ, article.getId(),
                UserEventType.ARTICLE_MARKED_UNREAD, article.getId());
    }

    @Test
    void editingAnArticleRecordsArticleEdited() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/edit")
                .with(TestAuth.loginAs(alice)).with(csrf())
                .param("title", "새 제목").param("url", "https://example.org").param("category", "AI"))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.ARTICLE_EDITED, article.getId());
    }

    @Test
    void updatingMemoRecordsMemoUpdated() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/memo")
                .with(TestAuth.loginAs(alice)).with(csrf()).param("memo", "새 메모"))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.MEMO_UPDATED, article.getId());
    }

    @Test
    void deletingAnArticleRecordsArticleDeleted() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/delete")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.ARTICLE_DELETED, article.getId());
    }

    @Test
    void addingAWordRecordsWordAdded() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/vocabularies")
                .with(TestAuth.loginAs(alice)).with(csrf())
                .param("word", "idempotent").param("meaning", "멱등"))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.WORD_ADDED, article.getId());
    }

    @Test
    void togglingMemorizedTwiceRecordsMemorizedThenUnmemorized() throws Exception {
        Vocabulary word = vocabularyRepository.save(new Vocabulary("w", "뜻", article.getId()));

        toggleWord(word);
        toggleWord(word);

        assertEvents(alice, UserEventType.WORD_MEMORIZED, article.getId(),
                UserEventType.WORD_UNMEMORIZED, article.getId());
    }

    @Test
    void deletingAWordRecordsWordDeleted() throws Exception {
        Vocabulary word = vocabularyRepository.save(new Vocabulary("w", "뜻", article.getId()));

        mockMvc.perform(post("/vocabularies/" + word.getId() + "/delete")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.WORD_DELETED, article.getId());
    }

    @Test
    void popupMemorizeRecordsWordMemorizedPerWord() throws Exception {
        Article other = saveArticle(alice, "https://example.com/other");
        Vocabulary w1 = vocabularyRepository.save(new Vocabulary("a", "뜻", article.getId()));
        Vocabulary w2 = vocabularyRepository.save(new Vocabulary("b", "뜻", other.getId()));

        mockMvc.perform(post("/vocabularies/memorize")
                .param("ids", w1.getId().toString()).param("ids", w2.getId().toString())
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.WORD_MEMORIZED, article.getId(),
                UserEventType.WORD_MEMORIZED, other.getId());
    }

    @Test
    void popupMemorizeOfAlreadyMemorizedWordRecordsNothing() throws Exception {
        Vocabulary word = new Vocabulary("a", "뜻", article.getId());
        word.markMemorized();
        word = vocabularyRepository.save(word);

        mockMvc.perform(post("/vocabularies/memorize")
                .param("ids", word.getId().toString())
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId())).isEmpty();
    }

    @Test
    void popupMemorizeWithDuplicateIdRecordsOnce() throws Exception {
        Vocabulary word = vocabularyRepository.save(new Vocabulary("a", "뜻", article.getId()));

        mockMvc.perform(post("/vocabularies/memorize")
                .param("ids", word.getId().toString()).param("ids", word.getId().toString())
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.WORD_MEMORIZED, article.getId());
    }

    @Test
    void otherUsersArticleRecordsNothing() throws Exception {
        User bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
        Article bobs = saveArticle(bob);
        String base = "/articles/" + bobs.getId();

        mockMvc.perform(get(base).with(TestAuth.loginAs(alice))).andExpect(status().isNotFound());
        mockMvc.perform(post(base + "/edit").with(TestAuth.loginAs(alice)).with(csrf())
                .param("title", "t").param("url", "https://example.com").param("category", "AI"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(base + "/delete").with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isNotFound());

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId())).isEmpty();
        assertThat(eventRepository.findByUserIdOrderByIdAsc(bob.getId())).isEmpty();
    }

    @Test
    void listViewRecordsNothing() throws Exception {
        mockMvc.perform(get("/articles").with(TestAuth.loginAs(alice))).andExpect(status().isOk());

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId())).isEmpty();
    }

    @Test
    void deletingAnArticleDoesNotRecordPerWordDeletes() throws Exception {
        vocabularyRepository.save(new Vocabulary("a", "뜻", article.getId()));
        vocabularyRepository.save(new Vocabulary("b", "뜻", article.getId()));

        mockMvc.perform(post("/articles/" + article.getId() + "/delete")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertEvents(alice, UserEventType.ARTICLE_DELETED, article.getId());
    }

    private void toggleRead() throws Exception {
        mockMvc.perform(post("/articles/" + article.getId() + "/read")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    private void toggleWord(Vocabulary word) throws Exception {
        mockMvc.perform(post("/vocabularies/" + word.getId() + "/toggle")
                .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    /** Expects exactly these (type, articleId) pairs, in order. */
    private void assertEvents(User user, Object... typeAndArticleId) {
        List<UserEvent> events = eventRepository.findByUserIdOrderByIdAsc(user.getId());
        assertThat(events).hasSize(typeAndArticleId.length / 2);
        for (int i = 0; i < events.size(); i++) {
            assertThat(events.get(i).getEventType()).isEqualTo(typeAndArticleId[2 * i]);
            assertThat(events.get(i).getArticleId()).isEqualTo(typeAndArticleId[2 * i + 1]);
        }
    }

    private Article saveArticle(User owner) {
        return saveArticle(owner, "https://example.com");
    }

    private Article saveArticle(User owner, String url) {
        Article a = new Article("제목", url, Category.AI, "메모");
        a.setUserId(owner.getId());
        return articleRepository.save(a);
    }
}
