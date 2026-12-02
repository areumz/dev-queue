package com.areumz.devqueue.auth;

import com.areumz.devqueue.domain.User;
import java.util.Map;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Google로 로그인한 사용자. LoginUser이므로 기존 화면 코드는 그대로 동작한다. */
public class GoogleLoginUser extends LoginUser implements OidcUser {
    private static final long serialVersionUID = 1L;

    private final OidcIdToken idToken;
    private final OidcUserInfo userInfo;

    public GoogleLoginUser(User user, OidcIdToken idToken, OidcUserInfo userInfo) {
        super(user.getId(), user.getUsername(), user.getNickname(), null);
        this.idToken = idToken;
        this.userInfo = userInfo;
    }

    @Override
    public String getName() {
        return getUsername();
    }

    @Override
    public Map<String, Object> getAttributes() {
        return getClaims();
    }

    @Override
    public Map<String, Object> getClaims() {
        return idToken.getClaims();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return userInfo;
    }

    @Override
    public OidcIdToken getIdToken() {
        return idToken;
    }
}
