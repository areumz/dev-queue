package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.ReadStatus;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.service.ArticleService;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.repository.jpa.SpringDataJpaUserEventRepository;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
@Transactional
class ArticleApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JsonMapper jsonMapper;

    @Autowired
    EntityManagerFactory emf;

    @Autowired
    EntityManager em;

    @Autowired
    ArticleService articleService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    @Autowired
    SpringDataJpaUserEventRepository eventRepository;

    User alice;
    User bob;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
    }

    @Test
    void listReturnsOnlyMyArticles() throws Exception {
        save(alice, "https://example.com/1", Category.AI);
        save(alice, "https://example.com/2", Category.JOB);
        save(bob, "https://example.com/3", Category.AI);

        asAlice(get("/api/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].userId").doesNotExist())
                .andExpect(jsonPath("$[1].userId").doesNotExist());
        asAlice(get("/api/articles").param("category", "AI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].category.code").value("AI"));
        expectError(asAlice(get("/api/articles").param("category", "XX")), 400, "INVALID_REQUEST");
    }

    @Test
    void detailRecordsView() throws Exception {
        Article article = save(alice, "https://example.com/1", Category.DEV_DOC);

        asAlice(get("/api/articles/" + article.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(article.getId()))
                .andExpect(jsonPath("$.category.code").value("DEV_DOC"))
                .andExpect(jsonPath("$.category.label").value("개발문서"))
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.read").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist());

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId()))
                .extracting(UserEvent::getEventType).containsExactly(UserEventType.ARTICLE_VIEWED);
    }

    @Test
    void detailOfOthersIs404() throws Exception {
        Long id = save(bob, "https://example.com/1", Category.AI).getId();
        String path = "/api/articles/" + id;

        expectError(asAlice(get(path)), 404, "NOT_FOUND");
        expectError(asAlice(json(put(path), body("t", "https://example.com/x", "JOB", ""))), 404, "NOT_FOUND");
        assertUnchanged(id);
        expectError(asAlice(delete(path)), 404, "NOT_FOUND");
        assertUnchanged(id);
        expectError(asAlice(json(put(path + "/memo"), "{\"memo\":\"m\"}")), 404, "NOT_FOUND");
        assertUnchanged(id);
    }

    // flush + clear: 메모리의 엔티티가 아니라 DB에 반영될 값을 본다
    private void assertUnchanged(Long id) {
        em.flush();
        em.clear();
        Article article = articleRepository.findById(id).orElseThrow();
        assertThat(article.getTitle()).isEqualTo("제목");
        assertThat(article.getUrl()).isEqualTo("https://example.com/1");
        assertThat(article.getCategory()).isEqualTo(Category.AI);
        assertThat(article.getMemo()).isEqualTo("메모");
    }

    @Test
    void createReturns201AndDto() throws Exception {
        String url = "https://example.com/a?utm_source=x";

        asAlice(json(post("/api/articles"), body("제목", url, "AI", "메모")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.url").value(url))
                .andExpect(jsonPath("$.memo").value("메모"))
                .andExpect(jsonPath("$.userId").doesNotExist());
        asAlice(json(post("/api/articles"),
                "{\"title\":\"t\",\"url\":\"https://example.com/no-memo\",\"category\":\"AI\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memo").value(""));
    }

    @Test
    void createDuplicateReturns409WithExistingId() throws Exception {
        Article first = save(alice, "https://example.com/a", Category.AI);

        expectError(asAlice(json(post("/api/articles"),
                body("t", "https://example.com/a?utm_source=x", "AI", ""))), 409, "DUPLICATE_ARTICLE")
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.articleId").value(first.getId()));
    }

    // 동시 요청 경로는 기존 글 id를 모른다. 필드를 생략하지 않고 null로 내보내야 한다
    @Test
    void duplicateWithoutIdSerializesNull() {
        String json = jsonMapper.writeValueAsString(
                new ApiExceptionHandler().duplicate(new DuplicateArticleException(null)));

        assertThat(json).contains("\"articleId\":null");
    }

    @Test
    void createRejectsNonHttpUrl() throws Exception {
        expectError(asAlice(json(post("/api/articles"), body("t", "javascript:alert(1)", "AI", ""))),
                400, "INVALID_URL");
    }

    @Test
    void createRejectsTooLongInput() throws Exception {
        String url = "https://example.com/";
        String longUrl = url + "a".repeat(256 - url.length());
        String longText = "가".repeat(256);

        expectError(asAlice(json(post("/api/articles"), body(longText, url, "AI", ""))), 400, "INVALID_REQUEST");
        expectError(asAlice(json(post("/api/articles"), body("t", longUrl, "AI", ""))), 400, "INVALID_REQUEST");
        expectError(asAlice(json(post("/api/articles"), body("t", url, "AI", longText))), 400, "INVALID_REQUEST");
        String path = "/api/articles/" + save(alice, "https://example.com/1", Category.AI).getId();
        expectError(asAlice(json(put(path + "/memo"), "{\"memo\":\"" + longText + "\"}")), 400, "INVALID_REQUEST");
        expectError(asAlice(json(put(path), body(longText, url, "AI", ""))), 400, "INVALID_REQUEST");
    }

    @Test
    void createRejectsBadBody() throws Exception {
        String url = "https://example.com/";
        for (String bad : new String[] {body("t", url, "XX", ""), "{\"title\":", "", body("", url, "AI", "")}) {
            expectError(asAlice(json(post("/api/articles"), bad)), 400, "INVALID_REQUEST");
        }
    }

    @Test
    void updateDeleteAndMemo() throws Exception {
        Article article = save(alice, "https://example.com/1", Category.AI);
        Long id = article.getId();
        vocabularyRepository.save(new Vocabulary("w", "뜻", id));
        String path = "/api/articles/" + id;

        asAlice(json(put(path), body("새 제목", "https://example.com/2", "JOB", "")))
                .andExpect(status().isNoContent());
        Article updated = articleRepository.findById(id).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("새 제목");
        assertThat(updated.getUrl()).isEqualTo("https://example.com/2");
        assertThat(updated.getCategory()).isEqualTo(Category.JOB);

        asAlice(json(put(path + "/memo"), "{\"memo\":\"새 메모\"}")).andExpect(status().isNoContent());
        assertThat(articleRepository.findById(id).orElseThrow().getMemo()).isEqualTo("새 메모");

        asAlice(delete(path)).andExpect(status().isNoContent());
        assertThat(articleRepository.findById(id)).isEmpty();
        assertThat(vocabularyRepository.findByArticleId(id)).isEmpty();
    }

    @Test
    void lookupFoundAndNotFound() throws Exception {
        Article mine = save(alice, "https://example.com/a", Category.AI);
        save(bob, "https://example.com/bobs", Category.AI);

        asAlice(get("/api/articles/lookup").param("url", "https://example.com/a?utm_source=x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.articleId").value(mine.getId()));
        for (String url : new String[] {"https://example.com/none", "https://example.com/bobs"}) {
            asAlice(get("/api/articles/lookup").param("url", url))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.found").value(false))
                    .andExpect(jsonPath("$.articleId").value(nullValue()));
        }
        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId())).isEmpty();
    }

    @Test
    void lookupRejectsBadUrl() throws Exception {
        expectError(asAlice(get("/api/articles/lookup")), 400, "INVALID_REQUEST");
        // 빈 값은 String으로 그대로 들어와서 서비스의 URL 검증에 걸린다
        expectError(asAlice(get("/api/articles/lookup").param("url", "")), 400, "INVALID_URL");
        expectError(asAlice(get("/api/articles/lookup").param("url", "ftp://x")), 400, "INVALID_URL");
    }

    @Test
    void statusChangeReturns204AndPersists() throws Exception {
        Long id = save(alice, "https://example.com/1", Category.AI).getId();
        for (String s : new String[] {"IN_PROGRESS", "DONE", "WAITING"}) {
            asAlice(json(put("/api/articles/" + id + "/status"), "{\"status\":\"" + s + "\"}"))
                    .andExpect(status().isNoContent());
            asAlice(get("/api/articles/" + id)).andExpect(jsonPath("$.status").value(s));
        }
    }

    @Test
    void statusInvalidValueIs400() throws Exception {
        String path = "/api/articles/" + save(alice, "https://example.com/1", Category.AI).getId() + "/status";
        for (String bad : new String[] {"{\"status\":\"XX\"}", "", "{}"}) {
            expectError(asAlice(json(put(path), bad)), 400, "INVALID_REQUEST");
        }
    }

    @Test
    void statusOfOthersIs404AndUnchanged() throws Exception {
        Long id = save(bob, "https://example.com/1", Category.AI).getId();

        expectError(asAlice(json(put("/api/articles/" + id + "/status"), "{\"status\":\"DONE\"}")),
                404, "NOT_FOUND");
        em.flush();
        em.clear();
        assertThat(articleRepository.findById(id).orElseThrow().getStatus()).isEqualTo(ReadStatus.WAITING);
    }

    @Test
    void statusWithoutCsrfIs403() throws Exception {
        Long id = save(alice, "https://example.com/1", Category.AI).getId();

        expectError(mockMvc.perform(json(put("/api/articles/" + id + "/status"), "{\"status\":\"DONE\"}")
                .with(TestAuth.loginAs(alice))), 403, "FORBIDDEN");
    }

    @Test
    void statusWithoutLoginIs401() throws Exception {
        expectError(mockMvc.perform(json(put("/api/articles/1/status"), "{\"status\":\"DONE\"}").with(csrf())),
                401, "UNAUTHENTICATED");
    }

    @Test
    void statusRecordsEventsButNotWhenUnchanged() throws Exception {
        Long id = save(alice, "https://example.com/1", Category.AI).getId();
        String path = "/api/articles/" + id + "/status";

        asAlice(json(put(path), "{\"status\":\"DONE\"}")).andExpect(status().isNoContent());
        asAlice(json(put(path), "{\"status\":\"DONE\"}")).andExpect(status().isNoContent());

        assertThat(eventRepository.findByUserIdOrderByIdAsc(alice.getId()))
                .extracting(UserEvent::getEventType).containsExactly(UserEventType.ARTICLE_MARKED_READ);
    }

    @Test
    void listIsNewestFirst() throws Exception {
        save(alice, "https://example.com/1", Category.AI);
        save(alice, "https://example.com/2", Category.AI);
        Long last = save(alice, "https://example.com/3", Category.AI).getId();

        asAlice(get("/api/articles")).andExpect(jsonPath("$[0].id").value(last));
    }

    @Test
    void createdAtIsIsoStringForNewArticleAndNullForLegacy() throws Exception {
        Long created = articleService.create(alice.getId(), "t", "https://example.com/new", Category.AI, "").getId();
        Long legacy = save(alice, "https://example.com/legacy", Category.AI).getId();

        asAlice(get("/api/articles/" + created))
                .andExpect(jsonPath("$.createdAt").value(matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[^Z+]*")));
        asAlice(get("/api/articles/" + legacy)).andExpect(jsonPath("$.createdAt").value(nullValue()));
    }

    @Test
    void requiresLogin() throws Exception {
        expectError(mockMvc.perform(get("/api/articles")), 401, "UNAUTHENTICATED");
        expectError(mockMvc.perform(get("/api/articles/lookup").param("url", "https://example.com")),
                401, "UNAUTHENTICATED");
        expectError(mockMvc.perform(json(post("/api/articles"), "{}").with(csrf())), 401, "UNAUTHENTICATED");
        expectError(mockMvc.perform(delete("/api/articles/1").with(csrf())), 401, "UNAUTHENTICATED");
    }

    @Test
    void listReturnsConstantQueries() throws Exception {
        save(alice, "https://example.com/0", Category.AI);
        long one = countListQueries(1);
        for (int i = 1; i < 10; i++) {
            save(alice, "https://example.com/" + i, Category.AI);
        }

        assertThat(countListQueries(10)).isEqualTo(one);
    }

    private long countListQueries(int expectedSize) throws Exception {
        em.flush();
        em.clear();
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        asAlice(get("/api/articles")).andExpect(jsonPath("$.length()").value(expectedSize));
        return stats.getPrepareStatementCount();
    }

    private Article save(User owner, String url, Category category) {
        Article article = new Article("제목", url, category, "메모");
        article.setUserId(owner.getId());
        return articleRepository.save(article);
    }

    private ResultActions asAlice(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(TestAuth.loginAs(alice)).with(csrf()));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String body(String title, String url, String category, String memo) {
        return """
                {"title":"%s","url":"%s","category":"%s","memo":"%s"}""".formatted(title, url, category, memo);
    }

    private static ResultActions expectError(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }
}
