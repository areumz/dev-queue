package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.service.GoogleAccountService;
import com.areumz.devqueue.service.GoogleAccountService.Linked;
import com.areumz.devqueue.service.GoogleAccountService.Reject;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class GoogleOidcUserServiceTest {

    private final GoogleAccountService accounts = mock(GoogleAccountService.class);
    private final OidcUser fromGoogle = new DefaultOidcUser(List.of(), new OidcIdToken("token",
            Instant.now(), Instant.now().plusSeconds(60),
            Map.of("sub", "sub-1", "email", "a@x.com", "email_verified", true, "name", "구글 이름")));
    private static final Instant NOW = Instant.parse("2026-12-19T00:00:00Z");
    private final GoogleOidcUserService service = new GoogleOidcUserService(accounts,
            Clock.fixed(NOW, ZoneOffset.UTC), request -> fromGoogle);
    private final MockHttpServletRequest http = new MockHttpServletRequest();

    @AfterEach
    void clearThreadState() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    /** 로그인한 사용자 id가 연결 의도를 만든 상태로 콜백이 들어온 것처럼 만든다. */
    private void linkAttempt(Long loggedInId, GoogleLinkIntent intent) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(http));
        http.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, intent);
        LoginUser me = new LoginUser(loggedInId, "alice", "앨리스", null);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(me, null, me.getAuthorities()));
    }

    private void linkResult(GoogleAccountService.LinkResult result) {
        when(accounts.linkToExisting(7L, "sub-1", "a@x.com", true)).thenReturn(result);
    }

    private void expectRejected(String code) {
        assertThatThrownBy(() -> service.loadUser(mock(OidcUserRequest.class)))
                .isInstanceOfSatisfying(GoogleLoginRejectedException.class,
                        e -> assertThat(e.getError().getErrorCode()).isEqualTo(code));
    }

    private void decision(GoogleAccountService.Decision decision) {
        when(accounts.decide("sub-1", "a@x.com", true, "구글 이름")).thenReturn(decision);
    }

    @Test
    void loginReturnsOurLoginUser() {
        User user = User.fromGoogle("google_abc", "구글이", "a@x.com", "sub-1");
        user.setId(7L);
        decision(new GoogleAccountService.Login(user));

        OidcUser principal = service.loadUser(mock(OidcUserRequest.class));

        assertThat(principal).isInstanceOf(LoginUser.class);
        assertThat(((LoginUser) principal).getId()).isEqualTo(7L);
        assertThat(principal.getName()).isEqualTo("google_abc");
        assertThat(principal.getSubject()).isEqualTo("sub-1");
    }

    @Test
    void linkIsNotALogin() {
        decision(new GoogleAccountService.Link(3L, "sub-1", "a@x.com"));

        assertThatThrownBy(() -> service.loadUser(mock(OidcUserRequest.class)))
                .isInstanceOfSatisfying(GoogleLinkRequiredException.class,
                        e -> assertThat(e.getLink().userId()).isEqualTo(3L));
    }

    @Test
    void rejectIsNotALogin() {
        decision(new GoogleAccountService.Reject(GoogleAccountService.Reject.CANNOT_LINK));

        assertThatThrownBy(() -> service.loadUser(mock(OidcUserRequest.class)))
                .isInstanceOf(GoogleLoginRejectedException.class);
    }

    @Test
    void linkModeLinksWhenEmailsMatch() {
        User alice = new User("alice", "hashed", "앨리스", null, null, "a@x.com");
        alice.setId(7L);
        linkAttempt(7L, new GoogleLinkIntent(7L, NOW));
        linkResult(new Linked(alice));

        OidcUser principal = service.loadUser(mock(OidcUserRequest.class));

        assertThat(principal).isInstanceOfSatisfying(GoogleLoginUser.class, p -> {
            assertThat(p.getId()).isEqualTo(7L);
            assertThat(p.getUsername()).isEqualTo("alice");
            assertThat(p.getSubject()).isEqualTo("sub-1");
        });
    }

    @Test
    void linkModeRejectsUnverifiedGoogleEmail() {
        linkAttempt(7L, new GoogleLinkIntent(7L, NOW));
        linkResult(new Reject(Reject.EMAIL_UNVERIFIED));

        expectRejected("email-unverified");
    }

    @Test
    void linkModeRejectsDifferentEmail() {
        linkAttempt(7L, new GoogleLinkIntent(7L, NOW));
        linkResult(new Reject(Reject.EMAIL_MISMATCH));

        expectRejected("email-mismatch");
    }

    @Test
    void linkModeRejectsSubLinkedElsewhere() {
        linkAttempt(7L, new GoogleLinkIntent(7L, NOW));
        linkResult(new Reject(Reject.ALREADY_LINKED));

        expectRejected("already-linked");
    }

    @Test
    void linkModeRejectsExpiredIntent() {
        linkAttempt(7L, new GoogleLinkIntent(7L, NOW.minus(Duration.ofMinutes(10))));

        expectRejected("expired");
        verifyNoInteractions(accounts);
    }

    @Test
    void linkModeRejectsOtherUsersIntent() {
        linkAttempt(8L, new GoogleLinkIntent(7L, NOW));

        expectRejected("expired");
        verifyNoInteractions(accounts);
    }

    @Test
    void linkModeRejectsIntentWithoutLogin() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(http));
        http.getSession().setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(7L, NOW));

        expectRejected("expired");
        verifyNoInteractions(accounts);
    }

    @Test
    void noIntentKeepsExistingLoginFlow() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(http));
        User user = User.fromGoogle("google_abc", "구글이", "a@x.com", "sub-1");
        user.setId(9L);
        decision(new GoogleAccountService.Login(user));

        OidcUser principal = service.loadUser(mock(OidcUserRequest.class));

        assertThat(((LoginUser) principal).getId()).isEqualTo(9L);
        assertThat(http.getSession(false)).isNull();   // 세션을 새로 만들지 않는다
    }

    @Test
    void linkModeDoesNotDeleteIntent() {
        GoogleLinkIntent intent = new GoogleLinkIntent(7L, NOW);
        linkAttempt(7L, intent);
        linkResult(new Reject(Reject.EMAIL_MISMATCH));
        expectRejected("email-mismatch");

        User alice = new User("alice", "hashed", "앨리스", null, null, "a@x.com");
        alice.setId(7L);
        linkResult(new Linked(alice));
        service.loadUser(mock(OidcUserRequest.class));

        assertThat(http.getSession().getAttribute(GoogleLinkIntent.SESSION_KEY)).isSameAs(intent);
    }
}
