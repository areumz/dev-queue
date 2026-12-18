package com.areumz.devqueue.controller.api;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/** 필터 단계의 401·403. 컨트롤러 전이라 ApiExceptionHandler를 타지 않는다. */
public final class ApiSecurityHandlers {

    private ApiSecurityHandlers() {
    }

    public static AuthenticationEntryPoint unauthenticated() {
        return (request, response, e) -> write(response, HttpServletResponse.SC_UNAUTHORIZED,
                "{\"code\":\"UNAUTHENTICATED\",\"message\":\"로그인이 필요해요\"}");
    }

    public static AccessDeniedHandler forbidden() {
        return (request, response, e) -> write(response, HttpServletResponse.SC_FORBIDDEN,
                "{\"code\":\"FORBIDDEN\",\"message\":\"허용되지 않은 요청이에요\"}");
    }

    private static void write(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }
}
