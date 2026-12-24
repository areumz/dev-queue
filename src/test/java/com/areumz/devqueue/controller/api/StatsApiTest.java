package com.areumz.devqueue.controller.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.service.ArticleService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class StatsApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleService articleService;

    @Autowired
    VocabularyRepository vocabularyRepository;

    User alice;
    User bob;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "x", "앨리스", Role.BACKEND, null));
        bob = userRepository.save(new User("bob", "x", "밥", Role.BACKEND, null));
    }

    ResultActions stats() throws Exception {
        return mockMvc.perform(get("/api/stats/home").with(TestAuth.loginAs(alice)));
    }

    @Test
    void returnsShapeWithoutUserId() throws Exception {
        stats().andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.articles").value(0))
                .andExpect(jsonPath("$.totals.done").value(0))
                .andExpect(jsonPath("$.totals.words").value(0))
                .andExpect(jsonPath("$.streakDays").value(0))
                .andExpect(jsonPath("$.days.length()").value(30))
                .andExpect(jsonPath("$.days[29].date").isString())
                .andExpect(jsonPath("$.userId").doesNotExist());
        mockMvc.perform(get("/api/stats/home")).andExpect(status().isUnauthorized());
    }

    @Test
    void thymeleafToggleDoneShowsUpInTodaysDoneCount() throws Exception {
        Article a = articleService.create(alice.getId(), "t", "https://example.com/a", Category.AI, "");
        mockMvc.perform(post("/articles/{id}/read", a.getId()).with(TestAuth.loginAs(alice)).with(csrf()));
        stats().andExpect(jsonPath("$.days[29].saved").value(1))
                .andExpect(jsonPath("$.days[29].done").value(1))
                .andExpect(jsonPath("$.totals.done").value(1))
                .andExpect(jsonPath("$.streakDays").value(1));
        mockMvc.perform(post("/articles/{id}/read", a.getId()).with(TestAuth.loginAs(alice)).with(csrf()));
        stats().andExpect(jsonPath("$.days[29].done").value(0));
    }

    @Test
    void otherUsersDataIsNotMixedIn() throws Exception {
        Article b = articleService.create(bob.getId(), "t", "https://example.com/b", Category.AI, "");
        Vocabulary v = new Vocabulary("w", "m", b.getId());
        v.stampCreated(LocalDateTime.now());
        vocabularyRepository.save(v);
        stats().andExpect(jsonPath("$.totals.articles").value(0))
                .andExpect(jsonPath("$.totals.words").value(0))
                .andExpect(jsonPath("$.days[29].saved").value(0));
    }
}
