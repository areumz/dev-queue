package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class AccountApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    User alice;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice_acct", passwordEncoder.encode("oldpassword1"), "앨리스",
                Role.BACKEND, null, "a@x.com"));
    }

    private ResultActions changePassword(User u, String json) throws Exception {
        return mockMvc.perform(put("/api/me/password").with(TestAuth.loginAs(u)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions withdraw(User u, String json, MockHttpSession session) throws Exception {
        return mockMvc.perform(post("/api/me/withdraw").session(session).with(TestAuth.loginAs(u)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void changePasswordSucceeds() throws Exception {
        changePassword(alice, "{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"newpassword2\"}")
                .andExpect(status().isNoContent());
        String hash = userRepository.findById(alice.getId()).orElseThrow().getPassword();
        assertThat(passwordEncoder.matches("newpassword2", hash)).isTrue();
    }

    @Test
    void sameSessionStillWorksAfterPasswordChange() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(put("/api/me/password").session(session).with(TestAuth.loginAs(alice)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"newpassword2\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/me").session(session).with(TestAuth.loginAs(alice))).andExpect(status().isOk());
    }

    @Test
    void wrongCurrentPasswordIs400WrongPassword() throws Exception {
        changePassword(alice, "{\"currentPassword\":\"nope12345\",\"newPassword\":\"newpassword2\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
    }

    @Test
    void newPasswordViolatingRuleIs400() throws Exception {
        changePassword(alice, "{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"short\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void passwordlessAccountChangePasswordIs404() throws Exception {
        User g = userRepository.save(new User("google_acct1", null, "구글이", null, null, "g@x.com"));
        changePassword(g, "{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"newpassword2\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void changePasswordWithoutLoginIs401() throws Exception {
        mockMvc.perform(put("/api/me/password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"newpassword2\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordWithoutCsrfIs403() throws Exception {
        mockMvc.perform(put("/api/me/password").with(TestAuth.loginAs(alice)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"oldpassword1\",\"newPassword\":\"newpassword2\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void withdrawWithPasswordDeletesUserAndEndsSession() throws Exception {
        Long articleId = articleRepository.save(withOwner(alice)).getId();
        vocabularyRepository.save(new Vocabulary("w", "뜻", articleId));
        MockHttpSession session = new MockHttpSession();
        withdraw(alice, "{\"password\":\"oldpassword1\"}", session).andExpect(status().isNoContent());
        assertThat(userRepository.findById(alice.getId())).isEmpty();
        assertThat(articleRepository.findByUserId(alice.getId())).isEmpty();
        assertThat(vocabularyRepository.findByArticleId(articleId)).isEmpty();
        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void withdrawWrongPasswordIs400() throws Exception {
        withdraw(alice, "{\"password\":\"wrong12345\"}", new MockHttpSession())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        assertThat(userRepository.findById(alice.getId())).isPresent();
    }

    @Test
    void googleOnlyWithdrawNeedsPhrase() throws Exception {
        User g = userRepository.save(new User("google_acct2", null, "구글이", null, null, "g2@x.com"));
        withdraw(g, "{\"confirmPhrase\":\"아님\"}", new MockHttpSession())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_CONFIRM_PHRASE"));
        withdraw(g, "{\"confirmPhrase\":\"탈퇴합니다\"}", new MockHttpSession()).andExpect(status().isNoContent());
        assertThat(userRepository.findById(g.getId())).isEmpty();
    }

    @Test
    void withdrawWithoutBodyIs400() throws Exception {
        withdraw(alice, "{}", new MockHttpSession()).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/me/withdraw").with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.findById(alice.getId())).isPresent();
    }

    @Test
    void withdrawWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/me/withdraw").with(TestAuth.loginAs(alice))
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"oldpassword1\"}"))
                .andExpect(status().isForbidden());
    }

    private Article withOwner(User u) {
        Article a = new Article("제목", "https://example.com/acct", Category.DEV_DOC, null);
        a.setUserId(u.getId());
        return a;
    }
}
