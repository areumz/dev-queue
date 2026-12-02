package com.areumz.devqueue.auth;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

public class GoogleLoginRejectedException extends OAuth2AuthenticationException {
    private static final long serialVersionUID = 1L;

    public GoogleLoginRejectedException(String code) {
        super(code);
    }
}
