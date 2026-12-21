package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

class GoogleLinkSuccessHandlerTest {

    private final GoogleLinkSuccessHandler handler = new GoogleLinkSuccessHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void successWithIntentGoesToMypageLinkedAndClearsIntent() throws Exception {
        request.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(7L, Instant.now()));

        handler.onAuthenticationSuccess(request, response, loggedInAs(7L));

        assertThat(response.getRedirectedUrl()).isEqualTo("/mypage?google=linked");
        assertThat(request.getSession().getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
    }

    /** 기존 defaultSuccessUrl("/articles", true)와 같다: 저장된 요청이 있어도 /articles. */
    @Test
    void successWithoutIntentGoesToArticles() throws Exception {
        MockHttpServletRequest saved = new MockHttpServletRequest("GET", "/vocabulary");
        saved.setSession(request.getSession());
        new HttpSessionRequestCache().saveRequest(saved, response);

        handler.onAuthenticationSuccess(request, response, mock(Authentication.class));

        assertThat(response.getRedirectedUrl()).isEqualTo("/articles");
    }

    private static Authentication loggedInAs(Long id) {
        LoginUser user = new LoginUser(id, "alice", "앨리스", null);
        return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
    }

    /** 의도와 다른 계정(또는 LoginUser가 아닌 주체)으로 성공했으면 연결 성공이 아니다. */
    @Test
    void successWithIntentForAnotherUserIsAFailure() throws Exception {
        request.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(7L, Instant.now()));

        handler.onAuthenticationSuccess(request, response, loggedInAs(8L));

        assertThat(response.getRedirectedUrl()).isEqualTo("/mypage?google=failed");
        assertThat(request.getSession().getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();

        MockHttpServletResponse other = new MockHttpServletResponse();
        request.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(7L, Instant.now()));
        handler.onAuthenticationSuccess(request, other, mock(Authentication.class));
        assertThat(other.getRedirectedUrl()).isEqualTo("/mypage?google=failed");
    }
}
