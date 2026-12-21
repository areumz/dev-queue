package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class MeApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    User alice;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("alice_me", "hashed", "앨리스", Role.BACKEND, null, "a@x.com"));
    }

    private MockHttpServletRequestBuilder putMe(String json) {
        return put("/api/me").with(TestAuth.loginAs(alice)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void getMeReturnsFullProfile() throws Exception {
        mockMvc.perform(get("/api/me").with(TestAuth.loginAs(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice_me"))
                .andExpect(jsonPath("$.nickname").value("앨리스"))
                .andExpect(jsonPath("$.role").value("BACKEND"))
                .andExpect(jsonPath("$.email").value("a@x.com"))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andExpect(jsonPath("$.googleLinked").value(false))
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void getMeHasPasswordFalseForGoogleOnlyAccount() throws Exception {
        User g = userRepository.save(new User("google_me1", null, "구글이", null, null, "g@x.com"));
        mockMvc.perform(get("/api/me").with(TestAuth.loginAs(g)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPassword").value(false));
    }

    @Test
    void putMeUpdatesNicknameAndRole() throws Exception {
        mockMvc.perform(putMe("{\"nickname\":\"새이름\",\"role\":\"FRONTEND\",\"email\":\"a@x.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChanged").value(false))
                .andExpect(jsonPath("$.mail").doesNotExist());
        User saved = userRepository.findById(alice.getId()).orElseThrow();
        assertThat(saved.getNickname()).isEqualTo("새이름");
        assertThat(saved.getRole()).isEqualTo(Role.FRONTEND);
    }

    @Test
    void putMeRoleDetailOnlyKeptForEtc() throws Exception {
        mockMvc.perform(putMe("{\"nickname\":\"앨리스\",\"role\":\"BACKEND\",\"roleDetail\":\"x\",\"email\":\"a@x.com\"}"))
                .andExpect(status().isOk());
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getRoleDetail()).isNull();
    }

    @Test
    void putMeEmailChangeResetsVerificationAndReportsMail() throws Exception {
        mockMvc.perform(putMe("{\"nickname\":\"앨리스\",\"role\":\"BACKEND\",\"email\":\"new@x.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChanged").value(true))
                .andExpect(jsonPath("$.mail.status").value("SENT"))
                .andExpect(jsonPath("$.userId").doesNotExist());
        User saved = userRepository.findById(alice.getId()).orElseThrow();
        assertThat(saved.getEmail()).isEqualTo("new@x.com");
        assertThat(saved.isEmailVerified()).isFalse();
    }

    /** 이메일 중복은 저장 때가 아니라 인증 때 검사한다(UserService 정책). DUPLICATE_EMAIL 매핑은 인증 API에서 검증. */
    @Test
    void putMeDuplicateEmailIsAcceptedUntilVerification() throws Exception {
        userRepository.save(new User("bob_me", "hashed", "밥", null, null, "taken@x.com"));
        mockMvc.perform(putMe("{\"nickname\":\"앨리스\",\"email\":\"taken@x.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChanged").value(true));
    }

    @Test
    void putMeWithoutCsrfIs403() throws Exception {
        mockMvc.perform(put("/api/me").with(TestAuth.loginAs(alice))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void putMeWithoutLoginIs401() throws Exception {
        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void putMeRejectsBlankNicknameAndTooLong() throws Exception {
        mockMvc.perform(putMe("{\"nickname\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(putMe("{\"nickname\":\"" + "a".repeat(256) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void putMeWithoutNicknameKeepsExisting() throws Exception {
        mockMvc.perform(putMe("{\"role\":\"FRONTEND\",\"email\":\"a@x.com\"}"))
                .andExpect(status().isOk());
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getNickname()).isEqualTo("앨리스");
    }

    @Test
    void putMeOmittedEmailKeepsEmailAndVerification() throws Exception {
        alice.verifyEmail();
        userRepository.save(alice);
        mockMvc.perform(putMe("{\"nickname\":\"새이름\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChanged").value(false));
        User saved = userRepository.findById(alice.getId()).orElseThrow();
        assertThat(saved.getEmail()).isEqualTo("a@x.com");
        assertThat(saved.isEmailVerified()).isTrue();
    }

    @Test
    void putMeRejectsBlankInvalidEmailAndUnknownRole() throws Exception {
        for (String body : new String[] {"{\"email\":\"\"}", "{\"email\":\"  \"}", "{\"email\":\"nope\"}",
                "{\"role\":\"WIZARD\"}", "{\"roleDetail\":\"" + "a".repeat(256) + "\"}"}) {
            mockMvc.perform(putMe(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
    }

    @Test
    void putMeRoleEtcKeepsRoleDetail() throws Exception {
        mockMvc.perform(putMe("{\"role\":\"ETC\",\"roleDetail\":\"DBA\"}")).andExpect(status().isOk());
        User saved = userRepository.findById(alice.getId()).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.ETC);
        assertThat(saved.getRoleDetail()).isEqualTo("DBA");
    }

    @Test
    void putMeOmittedRoleKeepsRoleAndDetail() throws Exception {
        User etc = userRepository.save(new User("etc_me", "hashed", "기타", Role.ETC, "DBA", "e@x.com"));
        mockMvc.perform(put("/api/me").with(TestAuth.loginAs(etc)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"바뀜\"}"))
                .andExpect(status().isOk());
        User saved = userRepository.findById(etc.getId()).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.ETC);
        assertThat(saved.getRoleDetail()).isEqualTo("DBA");
    }

    @Test
    void putMeTrimsAndLowercasesPaddedEmail() throws Exception {
        mockMvc.perform(putMe("{\"email\":\" N@X.com \"}")).andExpect(status().isOk());
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getEmail()).isEqualTo("n@x.com");
    }

    @Test
    void putMeNormalizesEmailToLowercase() throws Exception {
        mockMvc.perform(putMe("{\"email\":\"New@X.COM\"}")).andExpect(status().isOk());
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getEmail()).isEqualTo("new@x.com");
    }
}
