package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.hamcrest.Matchers.nullValue;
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
import java.time.LocalDateTime;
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

    @Test
    void createWithContextSentenceStoresAndReturnsIt() throws Exception {
        String path = "/api/articles/" + mine.getId() + "/vocabularies";
        asAlice(body(post(path), "w", "뜻", "  문장 예시  "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contextSentence").value("문장 예시"))
                .andExpect(jsonPath("$.createdAt").isString());
        asAlice(get(path)).andExpect(jsonPath("$[0].contextSentence").value("문장 예시"))
                .andExpect(jsonPath("$[0].createdAt").isString());
    }

    @Test
    void createWithoutOrBlankContextSentenceStoresNull() throws Exception {
        String path = "/api/articles/" + mine.getId() + "/vocabularies";
        asAlice(add(path, "a", "뜻")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contextSentence").value(nullValue()));
        asAlice(body(post(path), "b", "뜻", "   ")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contextSentence").value(nullValue()));
    }

    @Test
    void contextSentenceBoundary() throws Exception {
        String path = "/api/articles/" + mine.getId() + "/vocabularies";
        asAlice(body(post(path), "w", "뜻", "a".repeat(500))).andExpect(status().isCreated());
        expectError(asAlice(body(post(path), "w", "뜻", "a".repeat(501))), 400, "INVALID_REQUEST");
    }

    @Test
    void updateChangesFieldsKeepsMemorizedAndArticle() throws Exception {
        Vocabulary v = new Vocabulary("old", "옛", mine.getId(), "예문");
        v.markMemorized();
        v.stampCreated(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        Long id = vocabularyRepository.save(v).getId();

        asAlice(body(put("/api/vocabularies/" + id), "new", "새", "새 예문")).andExpect(status().isNoContent());

        asAlice(get("/api/articles/" + mine.getId() + "/vocabularies"))
                .andExpect(jsonPath("$[0].word").value("new"))
                .andExpect(jsonPath("$[0].meaning").value("새"))
                .andExpect(jsonPath("$[0].contextSentence").value("새 예문"))
                .andExpect(jsonPath("$[0].memorized").value(true))
                .andExpect(jsonPath("$[0].articleId").value(mine.getId()))
                .andExpect(jsonPath("$[0].createdAt").value("2026-01-02T03:04:05"));
    }

    @Test
    void updateWithoutContextSentenceClearsIt() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "m", mine.getId(), "예문")).getId();
        asAlice(put("/api/vocabularies/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"w\",\"meaning\":\"m\"}")).andExpect(status().isNoContent());
        asAlice(get("/api/articles/" + mine.getId() + "/vocabularies"))
                .andExpect(jsonPath("$[0].contextSentence").value(nullValue()));
    }

    @Test
    void updateValidation() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "m", mine.getId())).getId();
        String path = "/api/vocabularies/" + id;
        String tooLong = "a".repeat(256);
        expectError(asAlice(body(put(path), "", "m", null)), 400, "INVALID_REQUEST");
        expectError(asAlice(body(put(path), " ", "m", null)), 400, "INVALID_REQUEST");
        expectError(asAlice(body(put(path), tooLong, "m", null)), 400, "INVALID_REQUEST");
        expectError(asAlice(body(put(path), "w", "", null)), 400, "INVALID_REQUEST");
        expectError(asAlice(body(put(path), "w", tooLong, null)), 400, "INVALID_REQUEST");
        expectError(asAlice(body(put(path), "w", "m", "a".repeat(501))), 400, "INVALID_REQUEST");
    }

    @Test
    void updateOfOthersIs404AndUnchanged() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "m", bobs.getId(), "e")).getId();
        expectError(asAlice(body(put("/api/vocabularies/" + id), "x", "y", "z")), 404, "NOT_FOUND");
        Vocabulary v = vocabularyRepository.findById(id).orElseThrow();
        assertThat(v.getWord()).isEqualTo("w");
        assertThat(v.getMeaning()).isEqualTo("m");
        assertThat(v.getContextSentence()).isEqualTo("e");
    }

    @Test
    void updateWithoutCsrfIs403() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "m", mine.getId())).getId();
        mockMvc.perform(body(put("/api/vocabularies/" + id), "x", "y", null).with(TestAuth.loginAs(alice)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void updateWithoutLoginIs401() throws Exception {
        mockMvc.perform(body(put("/api/vocabularies/1"), "x", "y", null).with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateRecordsWordEditedWithArticleId() throws Exception {
        Long id = vocabularyRepository.save(new Vocabulary("w", "m", mine.getId())).getId();
        asAlice(body(put("/api/vocabularies/" + id), "x", "y", null)).andExpect(status().isNoContent());
        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId()))
                .extracting(UserEvent::getEventType, UserEvent::getArticleId)
                .containsExactly(tuple(UserEventType.WORD_EDITED, mine.getId()));
    }

    @Test
    void legacyVocabularyHasNullCreatedAt() throws Exception {
        vocabularyRepository.save(new Vocabulary("w", "m", mine.getId()));
        asAlice(get("/api/articles/" + mine.getId() + "/vocabularies")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].createdAt").value(nullValue()))
                .andExpect(jsonPath("$[0].contextSentence").value(nullValue()));
    }

    private static MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder b, String word,
                                                      String meaning, String context) {
        String ctx = context == null ? "" : ",\"contextSentence\":\"%s\"".formatted(context);
        return b.contentType(MediaType.APPLICATION_JSON).content(
                "{\"word\":\"%s\",\"meaning\":\"%s\"%s}".formatted(word, meaning, ctx));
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
