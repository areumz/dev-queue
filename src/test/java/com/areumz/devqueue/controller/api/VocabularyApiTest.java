package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class VocabularyApiTest {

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
    Article mine;
    Article bobs;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        User bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
        mine = article(alice);
        bobs = article(bob);
    }

    @Test
    void addListToggleDelete() throws Exception {
        String path = "/api/articles/" + mine.getId() + "/vocabularies";

        asAlice(add(path, "idempotent", "멱등"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.word").value("idempotent"))
                .andExpect(jsonPath("$.meaning").value("멱등"))
                .andExpect(jsonPath("$.memorized").value(false))
                .andExpect(jsonPath("$.articleId").value(mine.getId()))
                .andExpect(jsonPath("$.userId").doesNotExist());
        Long id = vocabularyRepository.findByArticleId(mine.getId()).get(0).getId();

        asAlice(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));

        asAlice(post("/api/vocabularies/" + id + "/toggle")).andExpect(status().isNoContent());
        asAlice(get(path)).andExpect(jsonPath("$[0].memorized").value(true));
        asAlice(post("/api/vocabularies/" + id + "/toggle")).andExpect(status().isNoContent());
        asAlice(get(path)).andExpect(jsonPath("$[0].memorized").value(false));

        asAlice(delete("/api/vocabularies/" + id)).andExpect(status().isNoContent());
        asAlice(get(path)).andExpect(jsonPath("$.length()").value(0));

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId()))
                .extracting(UserEvent::getEventType)
                .containsExactly(UserEventType.WORD_ADDED, UserEventType.WORD_MEMORIZED,
                        UserEventType.WORD_UNMEMORIZED, UserEventType.WORD_DELETED);
    }

    @Test
    void othersResourcesAre404() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "뜻", bobs.getId())).getId();
        String path = "/api/articles/" + bobs.getId() + "/vocabularies";

        expectError(asAlice(get(path)), 404, "NOT_FOUND");
        expectError(asAlice(add(path, "w", "뜻")), 404, "NOT_FOUND");
        expectError(asAlice(post("/api/vocabularies/" + id + "/toggle")), 404, "NOT_FOUND");
        expectError(asAlice(delete("/api/vocabularies/" + id)), 404, "NOT_FOUND");
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        String path = "/api/articles/" + mine.getId() + "/vocabularies";
        String tooLong = "a".repeat(256);

        expectError(asAlice(add(path, "", "뜻")), 400, "INVALID_REQUEST");
        expectError(asAlice(add(path, tooLong, "뜻")), 400, "INVALID_REQUEST");
        expectError(asAlice(add(path, "w", " ")), 400, "INVALID_REQUEST");
        expectError(asAlice(add(path, "w", tooLong)), 400, "INVALID_REQUEST");
    }

    private Article article(User owner) {
        Article article = new Article("제목", "https://example.com/a", Category.AI, "");
        article.setUserId(owner.getId());
        return articleRepository.save(article);
    }

    private static MockHttpServletRequestBuilder add(String path, String word, String meaning) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"word":"%s","meaning":"%s"}""".formatted(word, meaning));
    }

    private ResultActions asAlice(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(TestAuth.loginAs(alice)).with(csrf()));
    }

    private static void expectError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }
}
