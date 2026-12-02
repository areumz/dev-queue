package com.areumz.devqueue.auth;

import com.areumz.devqueue.service.GoogleAccountService.RejectReason;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

public class GoogleLoginRejectedException extends OAuth2AuthenticationException {
    private static final long serialVersionUID = 1L;

    private final RejectReason reason;

    public GoogleLoginRejectedException(RejectReason reason) {
        super(reason.getCode());
        this.reason = reason;
    }

    public RejectReason getReason() {
        return reason;
    }
}
