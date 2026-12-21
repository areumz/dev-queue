package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.GoogleLinkIntent;
import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.GoogleAccountService;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 연결 시작. 이후 프론트가 /oauth2/authorization/google로 이동. */
@RestController
public class GoogleLinkApiController {

    private final GoogleAccountService googleAccounts;

    private final Clock clock;

    public GoogleLinkApiController(GoogleAccountService googleAccounts, Clock clock) {
        this.googleAccounts = googleAccounts;
        this.clock = clock;
    }

    @PostMapping("/api/me/google/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void start(@AuthenticationPrincipal LoginUser loginUser, HttpSession session) {
        googleAccounts.checkLinkable(loginUser.getId());
        session.setAttribute(GoogleLinkIntent.SESSION_KEY, new GoogleLinkIntent(loginUser.getId(), clock.instant()));
    }
}
