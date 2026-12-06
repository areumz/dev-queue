package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.service.GoogleAccountService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class GoogleOidcUserServiceTest {

    private final GoogleAccountService accounts = mock(GoogleAccountService.class);
    private final OidcUser fromGoogle = new DefaultOidcUser(List.of(), new OidcIdToken("token",
            Instant.now(), Instant.now().plusSeconds(60),
            Map.of("sub", "sub-1", "email", "a@x.com", "email_verified", true, "name", "구글 이름")));
    private final GoogleOidcUserService service = new GoogleOidcUserService(accounts, request -> fromGoogle);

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
}
