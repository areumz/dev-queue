package com.areumz.devqueue.controller.api;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class VocabularyListApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    User alice;
    User bob;
    Article first;
    Article second;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
        first = article(alice, "첫 글");
        second = article(alice, "둘째 글");
    }

    @Test
    void listsOnlyMyVocabularies() throws Exception {
        word(first, "a", "1");
        word(first, "b", "2");
        word(second, "c", "3");
        word(article(bob, "남의 글"), "x", "9");

        list("").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].userId").doesNotExist())
                .andExpect(jsonPath("$[0].word").value("c"))
                .andExpect(jsonPath("$[0].articleTitle").value("둘째 글"))
                .andExpect(jsonPath("$[0].articleId").value(second.getId()))
                .andExpect(jsonPath("$[2].articleTitle").value("첫 글"));
    }

    @Test
    void memorizedFilter() throws Exception {
        word(first, "done", "1").markMemorized();
        word(first, "todo", "2");

        list("?memorized=true").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].word").value("done"));
        list("?memorized=false").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].word").value("todo"));
        list("").andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void searchIsCaseInsensitiveOnWordAndMeaning() throws Exception {
        word(first, "apple", "사과");
        word(first, "pear", "배");

        list("?q=APP").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].word").value("apple"));
        list("?q=사과").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].word").value("apple"));
    }

    @Test
    void searchTreatsPercentAndUnderscoreLiterally() throws Exception {
        word(first, "100%", "m");
        word(first, "a_b", "m");
        word(first, "abc", "m");

        list("?q=%").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].word").value("100%"));
        list("?q=_").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].word").value("a_b"));
    }

    @Test
    void queryIsTrimmed() throws Exception {
        word(first, "apple", "1");
        word(first, "pear", "2");

        list("?q= app ").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].word").value("apple"));
    }

    @Test
    void nullMeaningDoesNotBreakSearchOrSort() throws Exception {
        word(first, "apple", null);
        word(first, "pear", "배");

        list("?q=pear").andExpect(jsonPath("$.length()").value(1));
        list("?q=배&sort=ALPHA").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void blankQueryReturnsAll() throws Exception {
        word(first, "a", "1");
        word(first, "b", "2");

        list("?q=").andExpect(jsonPath("$.length()").value(2));
        list("?q=  ").andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void sortModes() throws Exception {
        word(first, "Banana", "1");
        word(first, "apple", "2");
        word(first, "cherry", "3");
        word(first, "Apple", "4");

        list("").andExpect(jsonPath("$[0].word").value("Apple")).andExpect(jsonPath("$[3].word").value("Banana"));
        list("?sort=NEWEST").andExpect(jsonPath("$[0].word").value("Apple"));
        list("?sort=OLDEST").andExpect(jsonPath("$[0].word").value("Banana"))
                .andExpect(jsonPath("$[3].word").value("Apple"));
        // apple/Apple tie ignoring case -> id ascending
        list("?sort=ALPHA").andExpect(jsonPath("$[0].word").value("apple"))
                .andExpect(jsonPath("$[1].word").value("Apple"))
                .andExpect(jsonPath("$[2].word").value("Banana"))
                .andExpect(jsonPath("$[3].word").value("cherry"));
    }

    @Test
    void invalidSortOrMemorizedIs400() throws Exception {
        list("?sort=newest").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        list("?sort=BAD").andExpect(status().isBadRequest());
        list("?memorized=maybe").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void legacyNullCreatedAtIsReturnedAsNull() throws Exception {
        word(first, "old", "옛");

        list("").andExpect(jsonPath("$[0].createdAt").value(nullValue()));
    }

    @Test
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/vocabularies")).andExpect(status().isUnauthorized());
    }

    private ResultActions list(String query) throws Exception {
        var request = get("/api/vocabularies").with(TestAuth.loginAs(alice));
        if (!query.isEmpty()) {
            for (String pair : query.substring(1).split("&")) {
                String[] kv = pair.split("=", -1);
                request.param(kv[0], kv[1]);
            }
        }
        return mockMvc.perform(request);
    }

    private Article article(User owner, String title) {
        Article article = new Article(title, "https://example.com/" + title.hashCode(), Category.AI, "");
        article.setUserId(owner.getId());
        return articleRepository.save(article);
    }

    private Vocabulary word(Article article, String word, String meaning) {
        return vocabularyRepository.save(new Vocabulary(word, meaning, article.getId()));
    }
}
