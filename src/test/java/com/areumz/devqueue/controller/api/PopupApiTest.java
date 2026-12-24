package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class PopupApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EntityManagerFactory emf;

    @Autowired
    EntityManager em;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    User alice;
    User bob;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
    }

    @Test
    void popupDoesNotConsumeToday() throws Exception {
        for (int i = 0; i < 4; i++) {
            word(alice, i);
        }

        for (int call = 0; call < 2; call++) {
            popup().andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        }
        popup().andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].articleId").isNumber())
                .andExpect(jsonPath("$[0].articleTitle").value("제목"))
                .andExpect(jsonPath("$[0].articleHost").value("example.com"))
                .andExpect(jsonPath("$[0].userId").doesNotExist());
    }

    @Test
    void popupIncludesContextSentence() throws Exception {
        Vocabulary with = word(alice, 0);
        em.createNativeQuery("update vocabulary set context_sentence = '예문' where id = :id")
                .setParameter("id", with.getId()).executeUpdate();
        em.clear();
        popup().andExpect(jsonPath("$[0].contextSentence").value("예문"));
        em.createNativeQuery("update vocabulary set context_sentence = null where id = :id")
                .setParameter("id", with.getId()).executeUpdate();
        em.clear();
        popup().andExpect(jsonPath("$[0].contextSentence").value(nullValue()));
    }

    @Test
    void emptyWhenNoWords() throws Exception {
        popup().andExpect(status().isOk()).andExpect(content().json("[]"));

        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNull();
    }

    @Test
    void confirmMemorizesAndConsumes() throws Exception {
        Vocabulary first = word(alice, 0);
        Vocabulary second = word(alice, 1);
        Vocabulary third = word(alice, 2);

        confirm("{\"ids\":[%d,%d]}".formatted(first.getId(), second.getId())).andExpect(status().isNoContent());

        assertThat(memorized(first)).isTrue();
        assertThat(memorized(second)).isTrue();
        assertThat(memorized(third)).isFalse();
        popup().andExpect(content().json("[]"));
    }

    @Test
    void confirmWithEmptyIdsStillConsumes() throws Exception {
        word(alice, 0);
        for (String body : new String[] {"{\"ids\":[]}", "{}"}) {
            User user = userRepository.findById(alice.getId()).orElseThrow();
            user.updatePopupDate(null);
            popup().andExpect(jsonPath("$.length()").value(1));

            confirm(body).andExpect(status().isNoContent());

            popup().andExpect(content().json("[]"));
        }
    }

    @Test
    void confirmWithOthersWordIs404AndDoesNotConsume() throws Exception {
        Vocabulary mine = word(alice, 0);
        Vocabulary bobs = word(bob, 1);

        confirm("{\"ids\":[%d,%d]}".formatted(mine.getId(), bobs.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        assertThat(memorized(mine)).isFalse();
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNull();
        popup().andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void confirmWithNullIdIs400() throws Exception {
        confirm("{\"ids\":[null]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void confirmWithMoreThanThreeIdsIs400() throws Exception {
        Vocabulary first = word(alice, 0);
        String body = "{\"ids\":[%d,%d,%d,%d]}".formatted(first.getId(), word(alice, 1).getId(),
                word(alice, 2).getId(), word(alice, 3).getId());

        confirm(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertThat(memorized(first)).isFalse();
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNull();
    }

    @Test
    void unparsableStoredUrlHasNullHost() throws Exception {
        Vocabulary word = word(alice, 0);
        em.flush();
        em.createNativeQuery("update article set url = 'not a url' where id = :id")
                .setParameter("id", word.getArticleId()).executeUpdate();
        em.clear();

        popup().andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].articleHost").value(nullValue()));
    }

    @Test
    void popupQueryCountIsConstant() throws Exception {
        word(alice, 0);
        long one = countPopupQueries(1);
        for (int i = 1; i < 20; i++) {
            word(alice, i);
        }

        assertThat(countPopupQueries(3)).isEqualTo(one);
    }

    private long countPopupQueries(int expectedSize) throws Exception {
        em.flush();
        em.clear();
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        popup().andExpect(jsonPath("$.length()").value(expectedSize));
        return stats.getPrepareStatementCount();
    }

    private boolean memorized(Vocabulary vocabulary) {
        return vocabularyRepository.findById(vocabulary.getId()).orElseThrow().isMemorized();
    }

    private Vocabulary word(User owner, int n) {
        Article article = new Article("제목", "https://example.com/" + n, Category.AI, "");
        article.setUserId(owner.getId());
        articleRepository.save(article);
        return vocabularyRepository.save(new Vocabulary("w" + n, "뜻", article.getId()));
    }

    private ResultActions popup() throws Exception {
        return mockMvc.perform(get("/api/popup").with(TestAuth.loginAs(alice)));
    }

    private ResultActions confirm(String body) throws Exception {
        return mockMvc.perform(post("/api/popup/confirm").contentType(MediaType.APPLICATION_JSON).content(body)
                .with(TestAuth.loginAs(alice)).with(csrf()));
    }
}
