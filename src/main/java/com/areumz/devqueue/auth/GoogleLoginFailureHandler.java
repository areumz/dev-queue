package com.areumz.devqueue.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String code = "failed";
        if (exception instanceof GoogleLoginRejectedException rejected) {
            code = rejected.getReason().getCode();
        } else if (exception instanceof GoogleLinkRequiredException) {
            code = "cannot-link";
        }
        response.sendRedirect(request.getContextPath() + "/login?google=" + code);
    }
}
