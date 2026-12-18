package com.areumz.devqueue.controller.api;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ApiFoundationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    User alice;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice", "hashed", "앨리스", Role.BACKEND, null));
    }

    @Test
    void meRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void meReturnsLoggedInUser() throws Exception {
        mockMvc.perform(get("/api/me").with(TestAuth.loginAs(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alice.getId()))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.nickname").value("앨리스"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void csrfEndpointIsOpenWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.token", not("")));
    }

    @Test
    void writeWithoutCsrfIsForbiddenJson() throws Exception {
        mockMvc.perform(post("/api/popup/confirm").with(TestAuth.loginAs(alice)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void tokenFromCsrfEndpointPassesAWrite() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String body = mockMvc.perform(get("/api/csrf").session(session))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.token");

        mockMvc.perform(post("/api/popup/confirm").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-CSRF-TOKEN", token).with(TestAuth.loginAs(alice)))
                .andExpect(status().isNoContent());
    }

    // 매핑이 하나뿐이면 Spring Security가 그 핸들러를 모든 경로에 쓴다. 그 함정을 막는 테스트
    @Test
    void nonApiPathsKeepRedirectAndPlainForbidden() throws Exception {
        mockMvc.perform(get("/articles"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/articles").with(TestAuth.loginAs(alice)).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }
}
