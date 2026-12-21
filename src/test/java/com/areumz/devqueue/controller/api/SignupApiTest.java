package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class SignupApiTest {

    private static final String PASSWORD = "password123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    private static String unique() {
        return "s" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static String json(String username, String password, String email, String extra) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"username\":\"").append(username).append("\",\"password\":\"").append(password).append('"');
        if (email != null) {
            sb.append(",\"email\":\"").append(email).append('"');
        }
        return sb.append(extra).append('}').toString();
    }

    private ResultActions signup(String body, MockHttpSession session) throws Exception {
        return mockMvc.perform(post("/api/signup").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions signup(String body) throws Exception {
        return signup(body, new MockHttpSession());
    }

    private ResultActions signup(String name, String email) throws Exception {
        return signup(json(name, PASSWORD, email, ""));
    }

    @Test
    void signupCreatesUserAndReturns201() throws Exception {
        String name = unique();
        signup(name, name + "@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value(name))
                .andExpect(jsonPath("$.mail.status").value("SENT"))
                .andExpect(jsonPath("$.password").doesNotExist());
        User user = userRepository.findByUsername(name).orElseThrow();
        assertThat(user.getPassword()).startsWith("$2").isNotEqualTo(PASSWORD);
    }

    @Test
    void signupDoesNotLogIn() throws Exception {
        String name = unique();
        MockHttpSession session = new MockHttpSession();
        signup(json(name, PASSWORD, name + "@example.com", ""), session).andExpect(status().isCreated());
        assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNull();
        mockMvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void nicknameDefaultsToUsername() throws Exception {
        String a = unique();
        String b = unique();
        signup(json(a, PASSWORD, a + "@example.com", "")).andExpect(status().isCreated());
        signup(json(b, PASSWORD, b + "@example.com", ",\"nickname\":\"  \"")).andExpect(status().isCreated());
        assertThat(userRepository.findByUsername(a).orElseThrow().getNickname()).isEqualTo(a);
        assertThat(userRepository.findByUsername(b).orElseThrow().getNickname()).isEqualTo(b);
    }

    @Test
    void roleDetailStoredOnlyForEtc() throws Exception {
        String a = unique();
        String b = unique();
        signup(json(a, PASSWORD, a + "@example.com", ",\"role\":\"ETC\",\"roleDetail\":\"디자이너\""))
                .andExpect(status().isCreated());
        signup(json(b, PASSWORD, b + "@example.com", ",\"role\":\"BACKEND\",\"roleDetail\":\"무시\""))
                .andExpect(status().isCreated());
        User etc = userRepository.findByUsername(a).orElseThrow();
        assertThat(etc.getRole()).isEqualTo(Role.ETC);
        assertThat(etc.getRoleDetail()).isEqualTo("디자이너");
        assertThat(userRepository.findByUsername(b).orElseThrow().getRoleDetail()).isNull();
    }

    @Test
    void duplicateUsernameIs409() throws Exception {
        String name = unique();
        signup(name, name + "@example.com").andExpect(status().isCreated());
        signup(name, "other" + name + "@example.com").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_USERNAME"));
    }

    @Test
    void signupAcceptsEmailVerifiedElsewhere() throws Exception {
        String name = unique();
        String email = name + "@example.com";
        signup(name, email).andExpect(status().isCreated());
        User first = userRepository.findByUsername(name).orElseThrow();
        first.verifyEmail();
        userRepository.saveAndFlush(first);

        String unverified = unique();
        String verified = unique();
        signup(unverified, name + "-x@example.com").andExpect(status().isCreated());
        signup(verified, email.toUpperCase()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").doesNotExist());
        assertThat(userRepository.findByUsername(verified)).isPresent();
    }

    @Test
    void usernameIsTrimmed() throws Exception {
        String name = unique();
        signup(json("  " + name + "  ", PASSWORD, name + "@example.com", "")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(name));
        assertThat(userRepository.findByUsername(name)).isPresent();
    }

    @Test
    void passwordBoundariesAccepted() throws Exception {
        String a = unique();
        String b = unique();
        signup(json(a, "12345678", a + "@example.com", "")).andExpect(status().isCreated());
        signup(json(b, "가".repeat(24), b + "@example.com", "")).andExpect(status().isCreated());   // 72바이트
    }

    @Test
    void emailIsNormalized() throws Exception {
        String name = unique();
        signup(name, "  " + name.toUpperCase() + "@Example.COM ").andExpect(status().isCreated());
        assertThat(userRepository.findByUsername(name).orElseThrow().getEmail())
                .isEqualTo(name.toLowerCase() + "@example.com");
    }

    @Test
    void invalidInputIs400() throws Exception {
        String ok = unique();
        String email = ok + "@example.com";
        String[] bodies = {
                json(ok, "1234567", email, ""),
                json(ok, "가".repeat(25), email, ""),   // 75바이트
                json(ok, PASSWORD, "not-an-email", ""),
                json("   ", PASSWORD, email, ""),
                json("a".repeat(256), PASSWORD, email, ""),
                json(ok, PASSWORD, "a".repeat(250) + "@example.com", ""),
                "{\"password\":\"" + PASSWORD + "\",\"email\":\"" + email + "\"}",
                "{\"username\":\"" + ok + "\",\"email\":\"" + email + "\"}",
                json(ok, PASSWORD, email, ",\"roleDetail\":\"" + "a".repeat(256) + "\""),
                json(ok, PASSWORD, null, ""),
                json(ok, PASSWORD, "   ", ""),
                json(ok, PASSWORD, email, ",\"nickname\":\"" + "a".repeat(256) + "\""),
                json(ok, PASSWORD, email, ",\"role\":\"NOPE\""),
                ""
        };
        for (String body : bodies) {
            signup(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        assertThat(userRepository.findByUsername(ok)).isEmpty();
    }

    @Test
    void emojiNicknameAccepted() throws Exception {
        String name = unique();
        signup(json(name, PASSWORD, name + "@example.com", ",\"nickname\":\"개발자😀\""))
                .andExpect(status().isCreated());
        assertThat(userRepository.findByUsername(name).orElseThrow().getNickname()).isEqualTo("개발자😀");
    }

    @Test
    void signupWithoutCsrfIs403() throws Exception {
        String name = unique();
        mockMvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(json(name, PASSWORD, name + "@example.com", "")))
                .andExpect(status().isForbidden());
    }
}
