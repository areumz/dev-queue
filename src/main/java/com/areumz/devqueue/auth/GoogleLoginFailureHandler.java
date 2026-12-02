package com.areumz.devqueue.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {

    private final Clock clock;

    public GoogleLoginFailureHandler(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        if (exception instanceof GoogleLinkRequiredException link) {
            // 남이 심어 둔 세션에 연결 대기를 담지 않게 세션 ID와 CSRF 토큰을 바꾼다(세션 고정 공격 방지)
            request.getSession();
            request.changeSessionId();
            new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
            request.getSession().setAttribute(PendingGoogleLink.SESSION_KEY, new PendingGoogleLink(
                    link.getUserId(), link.getGoogleSub(), link.getEmail(), clock.instant()));
            response.sendRedirect(request.getContextPath() + "/oauth/link");
            return;
        }
        String code = exception instanceof GoogleLoginRejectedException rejected
                ? rejected.getReason().getCode() : "failed";
        response.sendRedirect(request.getContextPath() + "/login?google=" + code);
    }
}
