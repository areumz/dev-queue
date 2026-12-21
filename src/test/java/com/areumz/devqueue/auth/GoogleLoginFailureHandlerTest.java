package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.areumz.devqueue.service.GoogleAccountService;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

class GoogleLoginFailureHandlerTest {

    private final GoogleLoginFailureHandler handler = new GoogleLoginFailureHandler(Clock.systemUTC(),
            new HttpSessionCsrfTokenRepository());
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final Logger logger = (Logger) LoggerFactory.getLogger(GoogleLoginFailureHandler.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @BeforeEach
    void captureLogs() {
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void releaseLogs() {
        logger.detachAppender(logs);
    }

    @Test
    void linkRequiredKeepsAPendingLinkAndGoesToTheLinkPage() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLinkRequiredException(new GoogleAccountService.Link(3L, "sub-1", "a@x.com")));

        assertThat(response.getRedirectedUrl()).isEqualTo("/oauth/link");
        PendingGoogleLink pending =
                (PendingGoogleLink) request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY);
        assertThat(pending.getLink().userId()).isEqualTo(3L);
        assertThat(pending.getLink().googleSub()).isEqualTo("sub-1");
    }

    /** 세션 고정: 공격자가 알고 있는 세션 ID와 CSRF 토큰에는 연결 대기를 담지 않는다. */
    @Test
    void linkRequiredChangesTheSessionIdAndDropsTheCsrfToken() throws Exception {
        String before = request.getSession().getId();
        HttpSessionCsrfTokenRepository csrfTokens = new HttpSessionCsrfTokenRepository();
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);

        handler.onAuthenticationFailure(request, response,
                new GoogleLinkRequiredException(new GoogleAccountService.Link(3L, "sub-1", "a@x.com")));

        assertThat(request.getSession().getId()).isNotEqualTo(before);
        assertThat(csrfTokens.loadToken(request)).isNull();
        assertThat(request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY)).isNotNull();
    }

    @Test
    void failureLogsOnlyTheErrorCode() throws Exception {
        handler.onAuthenticationFailure(request, response, new OAuth2AuthenticationException(
                new OAuth2Error("invalid_token_response", "private@x.com sub-1", null), "private message"));

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=failed");
        assertThat(logs.list).singleElement().satisfies(event -> {
            assertThat(event.getFormattedMessage()).isEqualTo("google login failed: invalid_token_response");
            assertThat(event.getThrowableProxy()).isNull();
        });
    }

    /** 콜백의 error 파라미터가 그대로 오류 코드가 되므로, 코드 모양이 아니면 로그에 싣지 않는다. */
    @Test
    void anErrorCodeWithUnexpectedCharactersIsNotLogged() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new OAuth2AuthenticationException("x\nWARN forged private@x.com"));

        assertThat(logs.list).singleElement().satisfies(event ->
                assertThat(event.getFormattedMessage()).isEqualTo("google login failed: invalid"));
    }

    @Test
    void aNonOAuth2FailureLogsNoDetail() throws Exception {
        handler.onAuthenticationFailure(request, response, new BadCredentialsException("private@x.com"));

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=failed");
        assertThat(logs.list).singleElement().satisfies(event ->
                assertThat(event.getFormattedMessage()).isEqualTo("google login failed: unknown"));
    }

    @Test
    void linkRequiredIsNotLoggedAsAFailure() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLinkRequiredException(new GoogleAccountService.Link(3L, "sub-1", "a@x.com")));

        assertThat(logs.list).isEmpty();
    }

    @Test
    void rejectionGoesToLoginWithItsCodeAndKeepsNothing() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLoginRejectedException(GoogleAccountService.Reject.CANNOT_LINK));

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=cannot-link");
        assertThat(request.getSession().getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
    }

    // ---- 연결 의도가 있을 때(로그인한 사용자가 마이페이지에서 연결을 시작함) ----

    private void withIntent() {
        request.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(7L, Instant.now()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"email-unverified", "email-mismatch", "already-linked", "expired", "retry"})
    void failureWithIntentRedirectsToMypageWithCodeAndClearsIntent(String code) throws Exception {
        withIntent();

        handler.onAuthenticationFailure(request, response, new GoogleLoginRejectedException(code));

        assertThat(response.getRedirectedUrl()).isEqualTo("/mypage?google=" + code);
        assertThat(request.getSession().getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
    }

    /** Google 동의 화면에서 취소(access_denied)하면 사용자 서비스는 불리지 않는다. 의도가 남아 있어 연결 시도임을 안다. */
    @Test
    void oauthErrorOrCancelWithIntentGoesToFailed() throws Exception {
        withIntent();

        handler.onAuthenticationFailure(request, response,
                new OAuth2AuthenticationException(new OAuth2Error("access_denied")));

        assertThat(response.getRedirectedUrl()).isEqualTo("/mypage?google=failed");
        assertThat(request.getSession().getAttribute(GoogleLinkIntent.SESSION_KEY)).isNull();
    }

    /**
     * 세션에 저장된 로그인 정보는 건드리지 않는다. 실제 필터 체인에서도 로그인이 남는 것은
     * GoogleLinkApiTest.afterFailedLinkApiMeStillReturns200WithSameAccount가 확인한다.
     */
    @Test
    void failureWithIntentKeepsUserLoggedIn() throws Exception {
        SecurityContextImpl login = new SecurityContextImpl();
        request.getSession().setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, login);
        String sessionId = request.getSession().getId();
        withIntent();

        handler.onAuthenticationFailure(request, response, new GoogleLoginRejectedException("email-mismatch"));

        assertThat(request.getSession().getId()).isEqualTo(sessionId);
        assertThat(request.getSession().getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
                .isSameAs(login);
    }

    @Test
    void failureWithoutIntentUnchanged() throws Exception {
        handler.onAuthenticationFailure(request, response,
                new GoogleLoginRejectedException(GoogleAccountService.Reject.EMAIL_UNVERIFIED));
        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=email-unverified");

        MockHttpServletResponse linkResponse = new MockHttpServletResponse();
        handler.onAuthenticationFailure(request, linkResponse,
                new GoogleLinkRequiredException(new GoogleAccountService.Link(3L, "sub-1", "a@x.com")));
        assertThat(linkResponse.getRedirectedUrl()).isEqualTo("/oauth/link");
    }
}
