package com.areumz.devqueue.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/** API 로그아웃과 탈퇴가 같이 쓴다. */
@Component
public class ApiSessionEnder {

    private final CsrfTokenRepository csrfTokens;

    public ApiSessionEnder(CsrfTokenRepository csrfTokens) {
        this.csrfTokens = csrfTokens;
    }

    public void end(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        new CsrfLogoutHandler(csrfTokens).logout(request, response, authentication);   // 로그인 중 CSRF 토큰 폐기
        new SecurityContextLogoutHandler().logout(request, response, authentication);   // 세션 끊음
    }
}
