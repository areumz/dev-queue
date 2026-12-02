package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.auth.GoogleLoginUser;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class GoogleLoginFlowTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    SecurityFilterChain securityFilterChain;

    /** Google 토큰은 서버 메모리의 공용 저장소가 아니라 세션에만 둔다(로그아웃·탈퇴 때 같이 사라진다). */
    @Test
    void googleTokensAreKeptInTheSession() {
        OAuth2LoginAuthenticationFilter filter = securityFilterChain.getFilters().stream()
                .filter(OAuth2LoginAuthenticationFilter.class::isInstance)
                .map(OAuth2LoginAuthenticationFilter.class::cast)
                .findFirst().orElseThrow();

        assertThat(ReflectionTestUtils.getField(filter, "authorizedClientRepository"))
                .isInstanceOf(HttpSessionOAuth2AuthorizedClientRepository.class);
    }

    @Test
    void loginAndSignupPagesHaveTheGoogleButton() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString("/oauth2/authorization/google")))
                .andExpect(content().string(containsString("먼저 아이디로 로그인해 이메일을 인증한 뒤")));
        mockMvc.perform(get("/signup"))
                .andExpect(content().string(containsString("/oauth2/authorization/google")));
    }

    @Test
    void theButtonRedirectsToGoogleWithOurRedirectUri() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://accounts.google.com/")))
                .andExpect(header().string("Location", containsString("scope=openid")))
                .andExpect(header().string("Location",
                        containsString("devqueue.test/login/oauth2/code/google")));
    }

    @Test
    void aCallbackWeDidNotStartFails() throws Exception {
        mockMvc.perform(get("/login/oauth2/code/google").param("code", "x").param("state", "y"))
                .andExpect(redirectedUrl("/login?google=failed"));
    }

    @Test
    void loginPageShowsAMessageForKnownCodesOnly() throws Exception {
        mockMvc.perform(get("/login").param("google", "cannot-link"))
                .andExpect(content().string(containsString("Google을 연결할 수 없어요")));
        mockMvc.perform(get("/login").param("google", "retry"))
                .andExpect(content().string(containsString("다시 시도해 주세요.")));
        mockMvc.perform(get("/login").param("google", "unknown-code"))
                .andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("googleError"))
                .andExpect(content().string(not(containsString("unknown-code"))));
    }

    @Test
    void aGoogleLoggedInUserCanUseExistingPages() throws Exception {
        User user = userRepository.save(User.fromGoogle("google_abc", "구글이", "g@x.com", "sub-1"));
        OidcIdToken idToken = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "sub-1"));
        GoogleLoginUser principal = new GoogleLoginUser(user, idToken, null);

        mockMvc.perform(get("/mypage").with(authentication(
                        new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("구글이")));
    }
}
