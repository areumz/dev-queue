package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.auth.LoginUserDetailsService;
import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.TokenService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.RecordingMailSender;
import com.areumz.devqueue.support.TestAuth;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class PasswordlessAccountTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TokenService tokenService;

    @Autowired
    RecordingMailSender mailSender;

    @Autowired
    EntityManager em;

    @Autowired
    LoginUserDetailsService loginUserDetailsService;

    User google;

    @BeforeEach
    void setUp() {
        mailSender.clear();
        User user = new User("google_abc123", null, "구글이", null, null, "g@x.com");
        user.verifyEmail();
        google = userRepository.save(user);
    }

    private ResultActions withdraw(String phrase) throws Exception {
        return mockMvc.perform(post("/mypage/withdraw").with(TestAuth.loginAs(google)).with(csrf())
                .param("confirmPhrase", phrase));
    }

    private boolean exists() {
        em.flush();
        em.clear();
        return userRepository.findById(google.getId()).isPresent();
    }

    @Test
    void passwordLoginFailsLikeAWrongPassword() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("username", "google_abc123").param("password", "anything123"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void userDetailsServiceTreatsItAsAnUnknownUsername() {
        assertThatThrownBy(() -> loginUserDetailsService.loadUserByUsername("google_abc123"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void passwordPagesAre404() throws Exception {
        mockMvc.perform(get("/mypage/password").with(TestAuth.loginAs(google)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/mypage/password").with(TestAuth.loginAs(google)).with(csrf())
                        .param("currentPassword", "x").param("newPassword", ""))
                .andExpect(status().isNotFound());
    }

    @Test
    void mypageHidesPasswordMenuAndGeneratedUsername() throws Exception {
        mockMvc.perform(get("/mypage").with(TestAuth.loginAs(google)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/mypage/password"))))
                .andExpect(content().string(not(containsString("google_abc123"))));
    }

    @Test
    void forgotPasswordSendsAGoogleNoticeWithoutALink() throws Exception {
        mockMvc.perform(post("/forgot-password").with(csrf()).param("email", "g@x.com"))
                .andExpect(status().isOk());

        assertThat(mailSender.sent()).hasSize(1);
        assertThat(mailSender.sent().get(0).body())
                .contains("Google로 로그인")
                .doesNotContain("token=")
                .doesNotContain("http");
    }

    @Test
    void googleNoticeIsLimitedToThreePerHour() throws Exception {
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/forgot-password").with(csrf()).param("email", "g@x.com"))
                    .andExpect(status().isOk());
        }

        assertThat(mailSender.sent()).hasSize(3);
    }

    @Test
    void aResetTokenCannotCreateAPassword() throws Exception {
        String token = tokenService.issue(google.getId(), EmailTokenType.RESET_PASSWORD).orElseThrow();

        mockMvc.perform(post("/reset-password").with(csrf())
                        .param("token", token).param("newPassword", "newpassword1"))
                .andExpect(content().string(containsString("올바르지 않거나 만료")));
        em.flush();
        em.clear();

        assertThat(userRepository.findById(google.getId()).orElseThrow().hasPassword()).isFalse();
    }

    @Test
    void withdrawFormAsksForThePhraseInsteadOfAPassword() throws Exception {
        mockMvc.perform(get("/mypage/withdraw").with(TestAuth.loginAs(google)))
                .andExpect(content().string(containsString("name=\"confirmPhrase\"")))
                .andExpect(content().string(not(containsString("type=\"password\""))));
    }

    @Test
    void wrongPhraseDoesNotWithdraw() throws Exception {
        withdraw("탈퇴").andExpect(status().isOk())
                .andExpect(content().string(containsString("정확히 입력해 주세요.")));

        assertThat(exists()).isTrue();
    }

    @Test
    void exactPhraseWithdraws() throws Exception {
        withdraw(" 탈퇴합니다 ").andExpect(redirectedUrl("/login?withdrawn"));

        assertThat(exists()).isFalse();
    }

    @Test
    void thePhraseDoesNotWorkForAnAccountWithAPassword() throws Exception {
        User alice = userRepository.save(new User("alice", "hashed", "앨리스", null, null));

        mockMvc.perform(post("/mypage/withdraw").with(TestAuth.loginAs(alice)).with(csrf())
                        .param("confirmPhrase", "탈퇴합니다"))
                .andExpect(status().isOk());
        em.flush();
        em.clear();

        assertThat(userRepository.findById(alice.getId())).isPresent();
    }

    @Test
    void anAccountWithAPasswordKeepsThePasswordMenuAndPasswordWithdrawal() throws Exception {
        User alice = userRepository.save(new User("alice_pw", "hashed", "앨리스", null, null));

        mockMvc.perform(get("/mypage").with(TestAuth.loginAs(alice)))
                .andExpect(content().string(containsString("/mypage/password")))
                .andExpect(content().string(containsString("alice_pw")));
        mockMvc.perform(get("/mypage/withdraw").with(TestAuth.loginAs(alice)))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(not(containsString("name=\"confirmPhrase\""))));
    }
}
