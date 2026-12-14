package com.areumz.devqueue.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.PasswordResetService;
import com.areumz.devqueue.service.TokenService;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.support.IntegrationTest;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class LoginLockTest {

    private static final String PASSWORD = "password123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TokenService tokenService;

    @Autowired
    PasswordResetService passwordResetService;

    // 카운터는 컨텍스트 안에 남으므로 테스트마다 고유한 이름을 쓴다
    private String newUser() {
        String name = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        userService.signup(name, PASSWORD, "닉", Role.BACKEND, null, null);
        return name;
    }

    private static String unique() {
        return "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private void attempt(String name, String password, String expectedRedirect) throws Exception {
        mockMvc.perform(post("/login").with(csrf()).param("username", name).param("password", password))
                .andExpect(redirectedUrl(expectedRedirect));
    }

    @Test
    void fifthWrongAttemptShowsTheNormalErrorAndSixthIsLocked() throws Exception {
        String name = newUser();
        for (int i = 0; i < 5; i++) {
            attempt(name, "wrong", "/login?error");
        }
        attempt(name, "wrong", "/login?locked");
    }

    @Test
    void correctPasswordIsRejectedWhileLocked() throws Exception {
        String name = newUser();
        for (int i = 0; i < 5; i++) {
            attempt(name, "wrong", "/login?error");
        }
        attempt(name, PASSWORD, "/login?locked");
    }

    @Test
    void successClearsTheCount() throws Exception {
        String name = newUser();
        for (int i = 0; i < 4; i++) {
            attempt(name, "wrong", "/login?error");
        }
        attempt(name, PASSWORD, "/articles");
        for (int i = 0; i < 4; i++) {
            attempt(name, "wrong", "/login?error");
        }
    }

    @Test
    void unknownUsernamesAreLockedTheSameWay() throws Exception {
        String name = unique();
        for (int i = 0; i < 5; i++) {
            attempt(name, "wrong", "/login?error");
        }
        attempt(name, "wrong", "/login?locked");
    }

    @Test
    void caseAndWhitespaceVariantsShareOneCounter() throws Exception {
        String base = unique();
        String[] variants = {base, base.toUpperCase(), " " + base + " ", base, base.toUpperCase()};
        for (String v : variants) {
            attempt(v, "wrong", "/login?error");
        }
        attempt(" " + base, "wrong", "/login?locked");
    }

    @Test
    void blankUsernameIsNotCounted() throws Exception {
        String name = newUser();
        for (int i = 0; i < 10; i++) {
            attempt("", "wrong", "/login?error");
        }
        attempt(name, PASSWORD, "/articles");
    }

    @Test
    void postWithoutCsrfTokenIsNotCounted() throws Exception {
        String name = newUser();
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/login").param("username", name).param("password", "wrong"))
                    .andExpect(status().isForbidden());
        }
        attempt(name, PASSWORD, "/articles");
    }

    @Test
    void getLoginIsNeverCounted() throws Exception {
        String name = newUser();
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/login?error").param("username", name)).andExpect(status().isOk());
        }
        attempt(name, PASSWORD, "/articles");
    }

    @Test
    void lockedPageShowsTheMessage() throws Exception {
        mockMvc.perform(get("/login?locked"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("로그인 시도가 너무 많아요")));
    }

    @Test
    void passwordResetClearsTheLock() throws Exception {
        String name = newUser();
        for (int i = 0; i < 5; i++) {
            attempt(name, "wrong", "/login?error");
        }
        attempt(name, PASSWORD, "/login?locked");
        User user = userRepository.findByUsername(name).orElseThrow();
        String raw = tokenService.issue(user.getId(), EmailTokenType.RESET_PASSWORD).orElseThrow();
        passwordResetService.resetPassword(raw, "brandnew123");
        attempt(name, "brandnew123", "/articles");
    }

    // 퍼센트 인코딩 경로로 /login 필터를 피해 갈 수 없어야 한다
    @Test
    void encodedLoginPathIsLockedAndCountedLikeLogin() throws Exception {
        String locked = newUser();
        for (int i = 0; i < 5; i++) {
            attempt(locked, "wrong", "/login?error");
        }
        mockMvc.perform(post(URI.create("/%6Cogin")).with(csrf())
                        .param("username", locked).param("password", PASSWORD))
                .andExpect(redirectedUrl("/login?locked"));

        String fresh = newUser();
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post(URI.create("/%6Cogin")).with(csrf())
                            .param("username", fresh).param("password", "wrong"))
                    .andExpect(redirectedUrl("/login?error"));
        }
        attempt(fresh, "wrong", "/login?locked");
    }

    // MySQL 콜레이션이 무시하는 문자를 끼워도 같은 카운터여야 한다
    @Test
    void invisibleCharacterVariantsShareOneCounter() throws Exception {
        String name = newUser();
        String[] variants = {
            name.substring(0, 3) + "\u00AD" + name.substring(3),
            name.substring(0, 4) + "\u200B" + name.substring(4),
            name, name.substring(0, 2) + "\u00AD\u200B" + name.substring(2), name};
        for (String v : variants) {
            attempt(v, "wrong", "/login?error");
        }
        attempt(name, PASSWORD, "/login?locked");
    }
}
