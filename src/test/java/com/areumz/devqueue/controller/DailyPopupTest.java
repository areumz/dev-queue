package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.service.VocabularyService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class DailyPopupTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    @Autowired
    VocabularyService vocabularyService;

    private User alice;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        Article a = new Article("글", "https://example.com", Category.AI, "");
        a.setUserId(alice.getId());
        articleRepository.save(a);
        vocabularyRepository.save(new Vocabulary("idempotent", "멱등", a.getId()));
    }

    @Test
    void popupShowsAgainOnRefreshUntilConfirmed() throws Exception {
        mockMvc.perform(get("/articles").with(TestAuth.loginAs(alice))).andExpect(model().attributeExists("popupWords"));
        mockMvc.perform(get("/articles").with(TestAuth.loginAs(alice))).andExpect(model().attributeExists("popupWords"));
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNull();
    }

    @Test
    void confirmingWithoutCheckingAnythingUsesUpTodaysPopup() throws Exception {
        mockMvc.perform(post("/vocabularies/memorize").with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(redirectedUrl("/articles"));
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNotNull();
        mockMvc.perform(get("/articles").with(TestAuth.loginAs(alice)))
                .andExpect(model().attributeDoesNotExist("popupWords"));
    }

    @Test
    void confirmingWithSomeoneElsesWordIs404AndKeepsTheDate() throws Exception {
        User bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
        Article b = new Article("밥글", "https://example.com/b", Category.AI, "");
        b.setUserId(bob.getId());
        articleRepository.save(b);
        Vocabulary bobsWord = vocabularyRepository.save(new Vocabulary("secret", "비밀", b.getId()));

        mockMvc.perform(post("/vocabularies/memorize").param("ids", bobsWord.getId().toString())
                        .with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate()).isNull();
    }

    @Test
    void takeTodayPopupWordsIsEmptyWithoutWordsAndKeepsDateUnset() {
        User bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));

        assertThat(vocabularyService.takeTodayPopupWords(bob.getId())).isEmpty();
        assertThat(userRepository.findById(bob.getId()).orElseThrow().getLastPopupDate()).isNull();
    }
}
