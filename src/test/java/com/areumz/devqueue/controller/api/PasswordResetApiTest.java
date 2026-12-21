package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.TokenService;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.RecordingMailSender;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class PasswordResetApiTest {

    private static final String OLD = "password123";
    private static final String NEW = "newpassword456";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    RecordingMailSender mailSender;

    @Autowired
    TokenService tokenService;

    private static String unique() {
        return "r" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private User newUser() {
        return userService.signup(unique(), OLD, "닉", Role.BACKEND, null, null);
    }

    private String token(User user) {
        return tokenService.issue(user.getId(), EmailTokenType.RESET_PASSWORD).orElseThrow();
    }

    private ResultActions json(String url, String body) throws Exception {
        return mockMvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return json("/api/reset-password", "{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}");
    }

    private ResultActions login(String name, String password) throws Exception {
        return json("/api/login", "{\"username\":\"" + name + "\",\"password\":\"" + password + "\"}");
    }

    private User verifiedUser() {
        String name = unique();
        userService.signup(name, OLD, "닉", Role.BACKEND, null, name + "@x.com");
        User user = userRepository.findByUsername(name).orElseThrow();
        user.verifyEmail();
        return userRepository.save(user);
    }

    @Test
    void forgotAlwaysReturns202ForKnownAndUnknownEmail() throws Exception {
        mailSender.clear();
        User user = verifiedUser();
        json("/api/forgot-password", "{\"email\":\"" + user.getEmail() + "\"}")
                .andExpect(status().isAccepted()).andExpect(content().string(""));
        // 테스트에서는 메일 실행기가 같은 스레드라 바로 관찰된다(기존 PasswordResetTest와 같음)
        assertThat(mailSender.sent()).hasSize(1);
        json("/api/forgot-password", "{\"email\":\"" + unique() + "@nobody.com\"}")
                .andExpect(status().isAccepted()).andExpect(content().string(""));
        assertThat(mailSender.sent()).hasSize(1);
    }

    @Test
    void forgotWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@x.com\"}")).andExpect(status().isForbidden());
    }

    @Test
    void forgotWithMalformedEmailIs400() throws Exception {
        json("/api/forgot-password", "{\"email\":\"not-an-email\"}").andExpect(status().isBadRequest());
        json("/api/forgot-password", "{\"email\":\"  \"}").andExpect(status().isBadRequest());
    }

    @Test
    void forgotNormalizesUppercaseEmail() throws Exception {
        mailSender.clear();
        User user = verifiedUser();
        assertThat(new ForgotRequest(" A@X.COM ").email()).isEqualTo("a@x.com");
        json("/api/forgot-password", "{\"email\":\" " + user.getEmail().toUpperCase(Locale.ROOT) + " \"}")
                .andExpect(status().isAccepted());
        assertThat(mailSender.sent()).hasSize(1);
        assertThat(mailSender.sent().get(0).to()).isEqualTo(user.getEmail());
    }

    @Test
    void getResetTokenValidIs204() throws Exception {
        mockMvc.perform(get("/api/reset-password").param("token", token(newUser())))
                .andExpect(status().isNoContent());
    }

    @Test
    void getResetTokenInvalidIs400() throws Exception {
        mockMvc.perform(get("/api/reset-password").param("token", "nope"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void getResetDoesNotConsumeToken() throws Exception {
        String raw = token(newUser());
        mockMvc.perform(get("/api/reset-password").param("token", raw)).andExpect(status().isNoContent());
        reset(raw, NEW).andExpect(status().isNoContent());
    }

    @Test
    void postResetChangesPasswordAndOldPasswordFails() throws Exception {
        User user = newUser();
        reset(token(user), NEW).andExpect(status().isNoContent());
        login(user.getUsername(), NEW).andExpect(status().isOk());
        login(user.getUsername(), OLD).andExpect(status().isUnauthorized());
    }

    @Test
    void secondResetWithSameTokenIs400() throws Exception {
        String raw = token(newUser());
        reset(raw, NEW).andExpect(status().isNoContent());
        reset(raw, "another789pass").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void resetWithWeakPasswordIs400() throws Exception {
        reset(token(newUser()), "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void resetWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"x\",\"newPassword\":\"" + NEW + "\"}")).andExpect(status().isForbidden());
    }
}
