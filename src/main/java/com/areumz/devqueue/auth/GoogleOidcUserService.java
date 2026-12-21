package com.areumz.devqueue.auth;

import com.areumz.devqueue.service.GoogleAccountService;
import com.areumz.devqueue.service.GoogleAccountService.Decision;
import com.areumz.devqueue.service.GoogleAccountService.Link;
import com.areumz.devqueue.service.GoogleAccountService.LinkResult;
import com.areumz.devqueue.service.GoogleAccountService.Linked;
import com.areumz.devqueue.service.GoogleAccountService.Login;
import com.areumz.devqueue.service.GoogleAccountService.Reject;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 로그인이 허용될 때만 사용자 return. 그 밖에는 예외를 던져 로그인x. 세션에 연결 의도가 있으면 연결 모드. */
@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final GoogleAccountService accounts;
    private final Clock clock;
    private final OAuth2UserService<OidcUserRequest, OidcUser> delegate;

    @Autowired
    public GoogleOidcUserService(GoogleAccountService accounts, Clock clock) {
        this(accounts, clock, new OidcUserService());
    }

    GoogleOidcUserService(GoogleAccountService accounts, Clock clock,
                          OAuth2UserService<OidcUserRequest, OidcUser> delegate) {
        this.accounts = accounts;
        this.clock = clock;
        this.delegate = delegate;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        // 기본 구현체인 OidcUserService는 null을 반환하지 않지만,
        // 다른 구현체가 사용될 경우를 대비해 null 반환을 방어
        OidcUser google = Objects.requireNonNull(delegate.loadUser(request));
        GoogleLinkIntent intent = currentIntent();
        if (intent != null) {
            return link(intent, google);
        }
        Decision decision = accounts.decide(google.getSubject(), google.getEmail(),
                Boolean.TRUE.equals(google.getEmailVerified()), google.getFullName());
        return switch (decision) {
            case Login login -> new GoogleLoginUser(login.user(), google.getIdToken(), google.getUserInfo());
            case Link link -> throw new GoogleLinkRequiredException(link);
            case Reject reject -> throw new GoogleLoginRejectedException(reject.code());
        };
    }

    /** 연결 모드. 의도는 읽기만 하고 지우지 x(성공·실패 핸들러가 지움). */
    private OidcUser link(GoogleLinkIntent intent, OidcUser google) {
        if (intent.isExpired(clock) || !intent.userId().equals(currentUserId())) {
            throw new GoogleLoginRejectedException(Reject.EXPIRED);
        }
        LinkResult result = accounts.linkToExisting(intent.userId(), google.getSubject(), google.getEmail(),
                Boolean.TRUE.equals(google.getEmailVerified()));
        return switch (result) {
            // 로그인 필터가 이 주체로 로그인 상태를 바꾸므로, 지금 로그인한 계정과 같은 id여야함
            case Linked linked -> new GoogleLoginUser(linked.user(), google.getIdToken(), google.getUserInfo());
            case Reject reject -> throw new GoogleLoginRejectedException(reject.code());
        };
    }

    // 연결 모드는 Boot의 RequestContextFilter(Security보다 먼저 실행)가 먼저 실행되어있어야함
    private static GoogleLinkIntent currentIntent() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpSession session = attributes.getRequest().getSession(false);
        return session != null && session.getAttribute(GoogleLinkIntent.SESSION_KEY) instanceof GoogleLinkIntent i
                ? i : null;
    }

    private static Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof LoginUser user ? user.getId() : null;
    }
}
