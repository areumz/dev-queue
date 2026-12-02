package com.areumz.devqueue.auth;

import com.areumz.devqueue.service.GoogleAccountService;
import com.areumz.devqueue.service.GoogleAccountService.Decision;
import com.areumz.devqueue.service.GoogleAccountService.Link;
import com.areumz.devqueue.service.GoogleAccountService.Login;
import com.areumz.devqueue.service.GoogleAccountService.Reject;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/** 로그인이 허용될 때만 사용자를 돌려준다. 그 밖에는 예외를 던져 로그인 상태가 생기지 않게 한다. */
@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final GoogleAccountService accounts;
    private final OAuth2UserService<OidcUserRequest, OidcUser> delegate;

    @Autowired
    public GoogleOidcUserService(GoogleAccountService accounts) {
        this(accounts, new OidcUserService());
    }

    GoogleOidcUserService(GoogleAccountService accounts, OAuth2UserService<OidcUserRequest, OidcUser> delegate) {
        this.accounts = accounts;
        this.delegate = delegate;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        // 인터페이스 선언상 null일 수 있다. OidcUserService는 null을 돌려주지 않는다.
        OidcUser google = Objects.requireNonNull(delegate.loadUser(request));
        Decision decision = accounts.decide(google.getSubject(), google.getEmail(),
                Boolean.TRUE.equals(google.getEmailVerified()), google.getFullName());
        return switch (decision) {
            case Login login -> new GoogleLoginUser(login.user(), google.getIdToken(), google.getUserInfo());
            case Link link -> throw new GoogleLinkRequiredException(link.userId(), link.googleSub(), link.email());
            case Reject reject -> throw new GoogleLoginRejectedException(reject.reason());
        };
    }
}
