package com.areumz.devqueue.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GoogleLoginFailureHandler.class);

    private final Clock clock;
    private final CsrfTokenRepository csrfTokens;

    public GoogleLoginFailureHandler(Clock clock, CsrfTokenRepository csrfTokens) {
        this.clock = clock;
        this.csrfTokens = csrfTokens;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        if (exception instanceof GoogleLinkRequiredException link) {
            // 남이 심어 둔 세션에 연결 대기를 담지 않게 세션 ID와 CSRF 토큰을 바꿈(세션 고정 공격 방지)
            request.getSession();
            request.changeSessionId();
            csrfTokens.saveToken(null, request, response);
            request.getSession().setAttribute(PendingGoogleLink.SESSION_KEY, new PendingGoogleLink(
                    link.getLink(), clock.instant()));
            response.sendRedirect(request.getContextPath() + "/oauth/link");
            return;
        }
        LOG.warn("google login failed: {}", errorCode(exception));
        String code = exception instanceof GoogleLoginRejectedException rejected
                ? rejected.getError().getErrorCode() : "failed";
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(GoogleLinkIntent.SESSION_KEY) != null) {
            // 마이페이지에서 시작한 연결. 세션의 로그인 정보는 건드리지 않는다(실패해도 로그인 유지)
            session.removeAttribute(GoogleLinkIntent.SESSION_KEY);
            response.sendRedirect(request.getContextPath() + "/mypage?google=" + code);
            return;
        }
        response.sendRedirect(request.getContextPath() + "/login?google=" + code);
    }

    /** 로그에는 OAuth2 오류 코드만 남김. (설명·예외 문구에는 개인정보가 실릴 수 있음) */
    private static String errorCode(AuthenticationException exception) {
        if (!(exception instanceof OAuth2AuthenticationException oauth)) {
            return "unknown";
        }
        // 콜백의 error 파라미터가 그대로 올 수 있어, 코드 모양이 아니면 싣지 않는다(로그 위조 방지)
        String code = oauth.getError().getErrorCode();
        return code.matches("[A-Za-z0-9_.-]{1,64}") ? code : "invalid";
    }
}
