package com.areumz.devqueue.controller.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.auth.GoogleLinkIntent;
import com.areumz.devqueue.auth.GoogleLoginUser;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import com.jayway.jsonpath.JsonPath;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 연결 시작 API와, 실제 Spring Security 필터 체인을 지나는 Google 콜백.
 * Google과의 통신(토큰 교환, ID 토큰 서명 확인, userinfo)만 가짜로 바꾼다.
 */
@IntegrationTest
@Transactional
// userinfo 엔드포인트를 부르지 않게 한다(ID 토큰의 클레임만 쓴다)
@TestPropertySource(properties = "spring.security.oauth2.client.provider.google.user-info-uri=")
class GoogleLinkApiTest {

    private static final String PASSWORD = "password123";

    /** 가짜 Google이 돌려줄 이메일. 테스트마다 정한다. */
    static volatile String googleEmail = "a@x.com";

    @TestConfiguration
    static class FakeGoogle {
        // 토큰 응답의 id_token 값에 인가 요청의 nonce 해시를 담아, 아래 디코더가 그대로 클레임에 넣는다
        @Bean
        OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> fakeTokenClient() {
            return grant -> OAuth2AccessTokenResponse.withToken("access")
                    .tokenType(OAuth2AccessToken.TokenType.BEARER)
                    .expiresIn(60)
                    .scopes(Set.of("openid"))
                    .additionalParameters(Map.of("id_token", grant.getAuthorizationExchange()
                            .getAuthorizationRequest().getAdditionalParameters().get("nonce")))
                    .build();
        }

        @Bean
        JwtDecoderFactory<ClientRegistration> fakeIdTokenDecoder() {
            return registration -> token -> Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .claim("iss", "https://accounts.google.com")
                    .claim("aud", List.of("test-client-id"))
                    .claim("sub", "google-sub-1")
                    .claim("email", googleEmail)
                    .claim("email_verified", true)
                    .claim("nonce", token)
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(60))
                    .build();
        }
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void resetFakeGoogle() {
        googleEmail = "a@x.com";
    }

    /** GET /api/csrf로 토큰을 받는다(프론트가 하는 것처럼). */
    private String fetchCsrf(MockHttpSession session) throws Exception {
        String body = mockMvc.perform(get("/api/csrf").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private User save(boolean verified) {
        String name = "g" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = new User(name, passwordEncoder.encode(PASSWORD), "앨리스", Role.BACKEND, null, "a@x.com");
        if (verified) {
            user.verifyEmail();
        }
        return userRepository.save(user);
    }

    // ---- POST /api/me/google/link ----

    @Test
    void linkIntentStoredFor204() throws Exception {
        User alice = save(true);
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/me/google/link").session(session).with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isNoContent());

        GoogleLinkIntent intent = (GoogleLinkIntent) session.getAttribute(GoogleLinkIntent.SESSION_KEY);
        assertThat(intent.userId()).isEqualTo(alice.getId());
    }

    @Test
    void linkRequiresVerifiedEmail() throws Exception {
        User alice = save(false);
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/me/google/link").session(session).with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        assertThat(session.getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
    }

    @Test
    void alreadyLinkedIs409() throws Exception {
        User alice = save(true);
        alice.linkGoogle("sub-old");

        mockMvc.perform(post("/api/me/google/link").with(TestAuth.loginAs(alice)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_LINKED"));
    }

    @Test
    void linkWithoutCsrfIs403() throws Exception {
        mockMvc.perform(post("/api/me/google/link").with(TestAuth.loginAs(save(true))))
                .andExpect(status().isForbidden());
    }

    @Test
    void linkWithoutLoginIs401() throws Exception {
        mockMvc.perform(post("/api/me/google/link").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    // ---- 실제 필터 체인을 지나는 콜백 ----

    /** 폼 로그인으로 세션에 로그인 정보를 실제로 저장한다(테스트용 주입이 아니라). */
    private MockHttpSession logIn(User user) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("username", user.getUsername()).param("password", PASSWORD))
                .andExpect(redirectedUrl("/articles"));
        return session;
    }

    /** 연결 시작 → Google로 이동(state 저장) → state를 돌려준다. */
    private String startLink(MockHttpSession session) throws Exception {
        mockMvc.perform(post("/api/me/google/link").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        return goToGoogle(session);
    }

    /** Google로 이동하는 주소에서 state를 꺼낸다(인가 요청은 세션에 저장된다). */
    private String goToGoogle(MockHttpSession session) throws Exception {
        String location = mockMvc.perform(get("/oauth2/authorization/google").session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        String state = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("state");
        return URLDecoder.decode(state, StandardCharsets.UTF_8);
    }

    private void expectMeIs(MockHttpSession session, User user, boolean googleLinked) throws Exception {
        mockMvc.perform(get("/api/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.username").value(user.getUsername()))
                .andExpect(jsonPath("$.googleLinked").value(googleLinked));
    }

    @Test
    void afterSuccessfulLinkApiMeIsSameAccountAndGoogleLinkedTrue() throws Exception {
        User alice = save(true);
        googleEmail = "A@X.com";
        MockHttpSession session = logIn(alice);
        String state = startLink(session);
        int usersBefore = userRepository.findAll().size();
        String sessionIdBefore = session.getId();
        String csrfBefore = fetchCsrf(session);

        mockMvc.perform(get("/login/oauth2/code/google").session(session).param("code", "c").param("state", state))
                .andExpect(redirectedUrl("/mypage?google=linked"));

        // 로그인 성공과 같다: 세션 ID가 바뀌고, 이전 CSRF 토큰은 더 이상 통하지 않는다
        assertThat(session.getId()).isNotEqualTo(sessionIdBefore);
        assertThat(userRepository.findAll().size()).isEqualTo(usersBefore);   // 새 계정이 생기지 않는다
        mockMvc.perform(post("/api/me/google/link").session(session).header("X-CSRF-TOKEN", csrfBefore))
                .andExpect(status().isForbidden());
        // 새로 받은 토큰은 CSRF 검사를 통과한다(이미 연결됐으므로 409)
        mockMvc.perform(post("/api/me/google/link").session(session).header("X-CSRF-TOKEN", fetchCsrf(session)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_LINKED"));

        assertThat(session.getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
        SecurityContext context = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(context.getAuthentication().getPrincipal()).isInstanceOfSatisfying(GoogleLoginUser.class,
                principal -> assertThat(principal.getId()).isEqualTo(alice.getId()));
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getGoogleSub()).isEqualTo("google-sub-1");
        expectMeIs(session, alice, true);
    }

    @Test
    void afterFailedLinkApiMeStillReturns200WithSameAccount() throws Exception {
        User alice = save(true);
        googleEmail = "other@x.com";
        MockHttpSession session = logIn(alice);
        String state = startLink(session);

        mockMvc.perform(get("/login/oauth2/code/google").session(session).param("code", "c").param("state", state))
                .andExpect(redirectedUrl("/mypage?google=email-mismatch"));

        assertThat(session.getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
        expectMeIs(session, alice, false);
    }

    @Test
    void cancelOnGoogleWithIntentGoesToMypageFailedAndKeepsLogin() throws Exception {
        User alice = save(true);
        MockHttpSession session = logIn(alice);
        String state = startLink(session);

        mockMvc.perform(get("/login/oauth2/code/google").session(session)
                        .param("error", "access_denied").param("state", state))
                .andExpect(redirectedUrl("/mypage?google=failed"));

        assertThat(session.getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
        expectMeIs(session, alice, false);
    }

    /** 의도 없이 들어온 콜백은 기존 Google 로그인 그대로(이미 연결된 sub이면 그 계정으로 로그인, /articles). */
    @Test
    void callbackWithoutIntentIsStillALogin() throws Exception {
        User bob = save(true);
        bob.linkGoogle("google-sub-1");
        MockHttpSession session = new MockHttpSession();
        String state = goToGoogle(session);

        mockMvc.perform(get("/login/oauth2/code/google").session(session).param("code", "c").param("state", state))
                .andExpect(redirectedUrl("/articles"));

        expectMeIs(session, bob, true);
    }
}
