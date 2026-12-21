package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.EmailVerificationService;
import com.areumz.devqueue.service.TokenService;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class EmailVerificationApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TokenService tokenService;

    @Autowired
    EmailVerificationService verificationService;

    private static String unique() {
        return "v" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private User newUser(String email) {
        return userService.signup(unique(), "password123", "닉", Role.BACKEND, null, email);
    }

    private String token(User user) {
        return tokenService.issue(user.getId(), EmailTokenType.VERIFY_EMAIL).orElseThrow();
    }

    private boolean verified(User user) {
        return userRepository.findById(user.getId()).orElseThrow().isEmailVerified();
    }

    private ResultActions postVerify(String token) throws Exception {
        return mockMvc.perform(post("/api/verify-email").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"" + token + "\"}"));
    }

    @Test
    void getVerifyChangesNothingAndReturnsAccount() throws Exception {
        User user = newUser(unique() + "@x.com");
        String raw = token(user);
        mockMvc.perform(get("/api/verify-email").param("token", raw))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value(user.getUsername()));
        assertThat(verified(user)).isFalse();
        postVerify(raw).andExpect(status().isNoContent());   // GET이 토큰을 쓰지 않았다
    }

    @Test
    void postVerifyMarksEmailVerified() throws Exception {
        User user = newUser(unique() + "@x.com");
        postVerify(token(user)).andExpect(status().isNoContent());
        assertThat(verified(user)).isTrue();
    }

    @Test
    void secondUseOfTokenIs400() throws Exception {
        String raw = token(newUser(unique() + "@x.com"));
        postVerify(raw).andExpect(status().isNoContent());
        postVerify(raw).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void invalidTokenIs400() throws Exception {
        mockMvc.perform(get("/api/verify-email").param("token", "nope"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        postVerify("nope").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void verifyFailsWith409WhenAnotherAccountVerifiedSameEmail() throws Exception {
        String email = unique() + "@x.com";
        User first = newUser(email);
        User second = newUser(email);
        String secondToken = token(second);
        postVerify(token(first)).andExpect(status().isNoContent());
        postVerify(secondToken).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
        assertThat(verified(second)).isFalse();
    }

    @Test
    void resendReturnsMailStatus() throws Exception {
        User user = newUser(unique() + "@x.com");
        mockMvc.perform(post("/api/me/email/resend").with(TestAuth.loginAs(user)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mail.status").value("SENT"));
    }

    @Test
    void resendWithoutLoginIs401() throws Exception {
        mockMvc.perform(post("/api/me/email/resend").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void resendWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/me/email/resend").with(TestAuth.loginAs(newUser(unique() + "@x.com"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void postVerifyWithEmptyObjectOrBodyIs400() throws Exception {
        mockMvc.perform(post("/api/verify-email").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(post("/api/verify-email").with(csrf())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void postVerifyWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"x\"}")).andExpect(status().isForbidden());
    }
}
