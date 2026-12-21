package com.areumz.devqueue.controller;

import com.areumz.devqueue.auth.LoginUserRefresher;
import com.areumz.devqueue.auth.PendingGoogleLink;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.service.AccountLinkService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Optional;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Google을 기존 계정에 연결. 여기까지는 로그인 전 상태. */
@Controller
public class OAuthLinkController {

    private final AccountLinkService linkService;
    private final LoginUserRefresher loginUserRefresher;
    private final Clock clock;
    private final CsrfTokenRepository csrfTokens;

    public OAuthLinkController(AccountLinkService linkService, LoginUserRefresher loginUserRefresher,
                               Clock clock, CsrfTokenRepository csrfTokens) {
        this.csrfTokens = csrfTokens;
        this.linkService = linkService;
        this.loginUserRefresher = loginUserRefresher;
        this.clock = clock;
    }

    @GetMapping("/oauth/link")
    public String form(HttpSession session, Model model) {
        PendingGoogleLink pending = pending(session);
        if (pending == null) {
            return "redirect:/login";
        }
        if (pending.isExpired(clock.instant())) {
            return drop(session, "expired");
        }
        Optional<User> candidate = linkService.candidate(pending);
        if (candidate.isEmpty()) {
            return drop(session, "cannot-link");
        }
        model.addAttribute("username", candidate.get().getUsername());
        return "oauthLink";
    }

    @PostMapping("/oauth/link")
    public String link(@RequestParam(defaultValue = "") String password, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession();
        PendingGoogleLink pending = pending(session);
        if (pending == null) {
            return "redirect:/login";
        }
        if (pending.isExpired(clock.instant())) {
            return drop(session, "expired");
        }
        int attempt = pending.nextAttempt();
        if (attempt > PendingGoogleLink.MAX_ATTEMPTS) {
            return drop(session, "too-many");
        }
        AccountLinkService.Outcome outcome = linkService.link(pending, password);
        return switch (outcome.result()) {
            case LINKED -> logIn(outcome.user(), request, response);
            case WRONG_PASSWORD -> {
                if (attempt >= PendingGoogleLink.MAX_ATTEMPTS) {
                    yield drop(session, "too-many");
                }
                model.addAttribute("error", "비밀번호가 올바르지 않습니다. (남은 횟수 "
                        + (PendingGoogleLink.MAX_ATTEMPTS - attempt) + "번)");
                yield form(session, model);
            }
            case UNAVAILABLE -> drop(session, "cannot-link");
            case CONFLICT -> drop(session, "retry");
        };
    }

    @PostMapping(value = "/oauth/link", params = "cancel")
    public String cancel(HttpSession session) {
        session.removeAttribute(PendingGoogleLink.SESSION_KEY);
        return "redirect:/login";
    }

    private String logIn(User user, HttpServletRequest request, HttpServletResponse response) {
        request.getSession().removeAttribute(PendingGoogleLink.SESSION_KEY);
        // 로그인 전에 쓰던 세션 ID와 CSRF 토큰은 버린다(세션 고정 공격 방지)
        request.changeSessionId();
        csrfTokens.saveToken(null, request, response);
        loginUserRefresher.refresh(user, request, response);
        return "redirect:/articles";
    }

    private static PendingGoogleLink pending(HttpSession session) {
        return session.getAttribute(PendingGoogleLink.SESSION_KEY) instanceof PendingGoogleLink p ? p : null;
    }

    private static String drop(HttpSession session, String code) {
        session.removeAttribute(PendingGoogleLink.SESSION_KEY);
        return "redirect:/login?google=" + code;
    }
}
