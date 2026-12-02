package com.areumz.devqueue.auth;

import com.areumz.devqueue.service.GoogleAccountService.Link;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

/** 로그인시키지 않고 연결 화면으로 보내야 한다. */
public class GoogleLinkRequiredException extends OAuth2AuthenticationException {
    private static final long serialVersionUID = 1L;

    private final Link link;

    public GoogleLinkRequiredException(Link link) {
        super("link_required");
        this.link = link;
    }

    public Link getLink() {
        return link;
    }
}
