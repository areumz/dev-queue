package com.areumz.devqueue.auth;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

/** 로그인시키지 않고 연결 화면으로 보내야 한다. */
public class GoogleLinkRequiredException extends OAuth2AuthenticationException {
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String googleSub;
    private final String email;

    public GoogleLinkRequiredException(Long userId, String googleSub, String email) {
        super("link_required");
        this.userId = userId;
        this.googleSub = googleSub;
        this.email = email;
    }

    public Long getUserId() {
        return userId;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public String getEmail() {
        return email;
    }
}
