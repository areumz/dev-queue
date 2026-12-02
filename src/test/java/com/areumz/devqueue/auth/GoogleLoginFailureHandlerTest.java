package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.areumz.devqueue.service.GoogleAccountService.RejectReason;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

class GoogleLoginFailureHandlerTest {

    private final GoogleLoginFailureHandler handler = new GoogleLoginFailureHandler(Clock.systemUTC());
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void linkRequiredKeepsAPendingLinkAndGoesToTheLinkPage() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLinkRequiredException(3L, "sub-1", "a@x.com"));

        assertThat(response.getRedirectedUrl()).isEqualTo("/oauth/link");
        PendingGoogleLink pending =
                (PendingGoogleLink) request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY);
        assertThat(pending.getUserId()).isEqualTo(3L);
        assertThat(pending.getGoogleSub()).isEqualTo("sub-1");
    }

    /** 세션 고정: 공격자가 알고 있는 세션 ID와 CSRF 토큰에는 연결 대기를 담지 않는다. */
    @Test
    void linkRequiredChangesTheSessionIdAndDropsTheCsrfToken() throws Exception {
        String before = request.getSession().getId();
        HttpSessionCsrfTokenRepository csrfTokens = new HttpSessionCsrfTokenRepository();
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);

        handler.onAuthenticationFailure(request, response,
                new GoogleLinkRequiredException(3L, "sub-1", "a@x.com"));

        assertThat(request.getSession().getId()).isNotEqualTo(before);
        assertThat(csrfTokens.loadToken(request)).isNull();
        assertThat(request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY)).isNotNull();
    }

    @Test
    void rejectionGoesToLoginWithItsCodeAndKeepsNothing() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLoginRejectedException(RejectReason.CANNOT_LINK));

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=cannot-link");
        assertThat(request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
    }
}
