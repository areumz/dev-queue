package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class LoginApiTest {

    private static final String PASSWORD = "password123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UserRepository userRepository;

    // 잠금 카운터는 컨텍스트 안에 남으므로 테스트마다 고유한 이름을 쓴다
    private static String unique() {
        return "l" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private String newUser() {
        String name = unique();
        userService.signup(name, PASSWORD, "닉", Role.BACKEND, null, null);
        return name;
    }

    private static String body(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private ResultActions login(String json) throws Exception {
        return mockMvc.perform(post("/api/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void expectInvalidCredentials(String name, String password) throws Exception {
        login(body(name, password)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    private void expectLocked(String name, String password) throws Exception {
        login(body(name, password)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"));
    }

    private void formAttempt(String name, String expectedRedirect) throws Exception {
        mockMvc.perform(post("/login").with(csrf()).param("username", name).param("password", "wrong"))
                .andExpect(redirectedUrl(expectedRedirect));
    }

    private String csrfToken(MockHttpSession session) throws Exception {
        String json = mockMvc.perform(get("/api/csrf").session(session))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    private ResultActions loginWithSession(MockHttpSession session, String token, String name) throws Exception {
        return mockMvc.perform(post("/api/login").session(session).header("X-CSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON).content(body(name, PASSWORD)));
    }

    private ResultActions write(MockHttpSession session, String token) throws Exception {
        return mockMvc.perform(post("/api/popup/confirm").session(session).header("X-CSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    @Test
    void loginSucceeds() throws Exception {
        String name = newUser();
        MockHttpSession session = new MockHttpSession();
        User user = userRepository.findByUsername(name).orElseThrow();

        loginWithSession(session, csrfToken(session), name)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.username").value(name))
                .andExpect(jsonPath("$.nickname").value("닉"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist());

        // 세션에 SecurityContext가 저장되어야 다음 요청이 로그인 상태다
        mockMvc.perform(get("/api/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(name));
    }

    @Test
    void usernameIsTrimmedLikeFormLogin() throws Exception {
        String name = newUser();
        login(body("  " + name + " ", PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(name));
    }

    @Test
    void wrongPasswordAndUnknownUserGetSameResponse() throws Exception {
        String name = newUser();
        MockHttpServletResponse wrong = login(body(name, "wrong")).andReturn().getResponse();
        MockHttpServletResponse unknown = login(body(unique(), "wrong")).andReturn().getResponse();

        assertThat(wrong.getStatus()).isEqualTo(401);
        assertThat(unknown.getStatus()).isEqualTo(wrong.getStatus());
        assertThat(unknown.getContentAsString()).isEqualTo(wrong.getContentAsString());
        assertThat(JsonPath.<String>read(wrong.getContentAsString(), "$.code")).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void googleOnlyAccountGetsSameInvalidCredentials() throws Exception {
        String google = unique();
        userRepository.save(new User(google, null, "구글", null, null, null));
        MockHttpServletResponse googleOnly = login(body(google, "anything")).andReturn().getResponse();
        MockHttpServletResponse unknown = login(body(unique(), "anything")).andReturn().getResponse();

        assertThat(googleOnly.getStatus()).isEqualTo(401);
        assertThat(googleOnly.getContentAsString()).isEqualTo(unknown.getContentAsString());
        assertThat(JsonPath.<String>read(googleOnly.getContentAsString(), "$.code"))
                .isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void lockedAfterFiveFailuresIs429() throws Exception {
        String name = newUser();
        for (int i = 0; i < 5; i++) {
            expectInvalidCredentials(name, "wrong");
        }
        expectLocked(name, PASSWORD);
    }

    @Test
    void caseVariantsShareTheCounter() throws Exception {
        String base = newUser();
        String[] variants = {base.substring(0, 1).toUpperCase() + base.substring(1), base, base.toUpperCase(),
            " " + base + " ", base + "  "};
        for (String v : variants) {
            expectInvalidCredentials(v, "wrong");
        }
        expectLocked(" " + base.toUpperCase(), PASSWORD);
    }

    @Test
    void counterSharedWithFormLogin() throws Exception {
        String formFirst = newUser();
        for (int i = 0; i < 3; i++) {
            formAttempt(formFirst, "/login?error");
        }
        for (int i = 0; i < 2; i++) {
            expectInvalidCredentials(formFirst, "wrong");
        }
        expectLocked(formFirst, PASSWORD);

        String apiFirst = newUser();
        for (int i = 0; i < 3; i++) {
            expectInvalidCredentials(apiFirst.toUpperCase(), "wrong");
        }
        for (int i = 0; i < 2; i++) {
            formAttempt(apiFirst, "/login?error");
        }
        formAttempt(apiFirst, "/login?locked");
    }

    @Test
    void successClearsCounter() throws Exception {
        String name = newUser();
        for (int i = 0; i < 4; i++) {
            expectInvalidCredentials(name, "wrong");
        }
        login(body(name, PASSWORD)).andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            expectInvalidCredentials(name, "wrong");
        }
    }

    @Test
    void brokenJsonIs400() throws Exception {
        login("{\"username\":").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void emptyBodyIs400() throws Exception {
        login("").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void missingFieldsIs400() throws Exception {
        login("{\"username\":\"someone\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        login("{\"password\":\"x\"}").andExpect(status().isBadRequest());
        login("{\"username\":1,\"password\":\"x\"}").andExpect(status().isBadRequest());
        login("[\"a\",\"b\"]").andExpect(status().isBadRequest());
    }

    @Test
    void oversizedBodyIs400() throws Exception {
        login(body("x".repeat(20_000), "y")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void loginWithoutCsrfIs403() throws Exception {
        String name = newUser();
        mockMvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(body(name, PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void loginChangesSessionId() throws Exception {
        String name = newUser();
        MockHttpSession session = new MockHttpSession();
        String token = csrfToken(session);
        String before = session.getId();

        String after = loginWithSession(session, token, name).andExpect(status().isOk())
                .andReturn().getRequest().getSession(false).getId();

        assertThat(after).isNotEqualTo(before);
    }

    @Test
    void loginRotatesCsrfToken() throws Exception {
        String name = newUser();
        MockHttpSession session = new MockHttpSession();
        String before = csrfToken(session);
        loginWithSession(session, before, name).andExpect(status().isOk());

        write(session, before).andExpect(status().isForbidden());
        write(session, csrfToken(session)).andExpect(status().isNoContent());
    }

    @Test
    void logoutInvalidatesSessionAndRotatesCsrf() throws Exception {
        String name = newUser();
        MockHttpSession session = new MockHttpSession();
        loginWithSession(session, csrfToken(session), name).andExpect(status().isOk());
        String loggedInToken = csrfToken(session);

        mockMvc.perform(post("/api/logout").session(session).header("X-CSRF-TOKEN", loggedInToken))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
        // 로그아웃 전 토큰으로는 다시 로그인할 수 없다
        mockMvc.perform(post("/api/login").session(session).header("X-CSRF-TOKEN", loggedInToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(name, PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutWithoutLoginIs401() throws Exception {
        mockMvc.perform(post("/api/logout").with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void logoutWithoutCsrfIs403() throws Exception {
        String name = newUser();
        MockHttpSession session = new MockHttpSession();
        loginWithSession(session, csrfToken(session), name).andExpect(status().isOk());

        mockMvc.perform(post("/api/logout").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/me").session(session)).andExpect(status().isOk());
    }
}
