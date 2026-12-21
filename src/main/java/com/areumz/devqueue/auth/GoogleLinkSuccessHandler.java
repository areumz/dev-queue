package com.areumz.devqueue.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Google 로그인 성공. 연결 의도가 있었으면 지우고 마이페이지로, 없으면 기존처럼 항상 /articles. */
@Component
public class GoogleLinkSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    public GoogleLinkSuccessHandler() {
        super("/articles");
        setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(GoogleLinkIntent.SESSION_KEY) instanceof GoogleLinkIntent intent) {
            session.removeAttribute(GoogleLinkIntent.SESSION_KEY);
            clearAuthenticationAttributes(request);
            // 연결을 시작한 그 계정으로 끝났을 때만 연결 성공으로 안내한다
            boolean sameUser = authentication.getPrincipal() instanceof LoginUser user
                    && intent.userId().equals(user.getId());
            getRedirectStrategy().sendRedirect(request, response,
                    sameUser ? "/mypage?google=linked" : "/mypage?google=failed");
            return;
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
