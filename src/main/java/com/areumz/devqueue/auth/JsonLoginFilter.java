package com.areumz.devqueue.auth;

import com.areumz.devqueue.controller.api.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /api/login. 본문 {username, password}를 읽어 폼 로그인과 같은 AuthenticationManager로 인증.
 * 직접 만든 필터에는 세션 처리가 자동으로 붙지 않으므로 생성자에서 모두 명시적으로 연결.
 */
public class JsonLoginFilter extends UsernamePasswordAuthenticationFilter {
    private static final int MAX_BODY_BYTES = 4096;
    private static final ApiError INVALID_CREDENTIALS =
            new ApiError("INVALID_CREDENTIALS", "아이디 또는 비밀번호가 올바르지 않아요");
    private static final ApiError LOGIN_LOCKED =
            new ApiError("LOGIN_LOCKED", "로그인 시도가 너무 많아요. 10분 뒤에 다시 시도해 주세요");

    // 로그인 성공 시 반환할 응답 DTO
    record LoginResult(Long id, String username, String nickname) {
    }

    // 요청에서 추출한 아이디, 비밀번호 담는 내부 객체
    private record Credentials(String username, String password) {
    }

    private final JsonMapper jsonMapper;
    private final LoginAttemptService attempts;

    public JsonLoginFilter(AuthenticationManager authenticationManager, JsonMapper jsonMapper,
                           LoginAttemptService attempts, CsrfTokenRepository csrfTokens) {
        super(authenticationManager);
        this.jsonMapper = jsonMapper;
        this.attempts = attempts;
        setRequiresAuthenticationRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/login"));
        // Security 6+는 SecurityContext를 자동 저장하지 않음. 다음 요청이 로그인 상태이려면 세션에 넣어야 함
        setSecurityContextRepository(new HttpSessionSecurityContextRepository());
        // 세션 고정 방지(세션 ID 교체) + 로그인 전 CSRF 토큰 폐기
        setSessionAuthenticationStrategy(new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens))));
        setAuthenticationSuccessHandler((request, response, authentication) -> {
            if (!(authentication.getPrincipal() instanceof LoginUser user)) {
                throw new IllegalStateException("unexpected principal");
            }
            write(response, HttpServletResponse.SC_OK,
                    new LoginResult(user.getId(), user.getUsername(), user.getNickname()));
        });
        // 아이디 없음·비밀번호 틀림·비밀번호 없는 계정 모두 같은 응답(가입 여부를 알려 주지 않기 위함)
        setAuthenticationFailureHandler((request, response, e) ->
                write(response, HttpServletResponse.SC_UNAUTHORIZED, INVALID_CREDENTIALS));
    }

    /** null을 돌려주면 응답을 이미 쓴 것으로 보고 체인을 멈춤 */
    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response) {
        Credentials credentials = read(request);
        if (credentials == null) {
            write(response, HttpServletResponse.SC_BAD_REQUEST, ApiError.INVALID_REQUEST);
            return null;
        }
        // 정규화는 LoginAttemptService. 기존 /login 과 동일한 로그인 시도 횟수 관리 로직 사용
        if (!attempts.tryAttempt(credentials.username())) {
            write(response, 429, LOGIN_LOCKED);
            return null;
        }
        // 폼 로그인 필터와 같이 아이디만 앞뒤 공백을 자름
        UsernamePasswordAuthenticationToken token = UsernamePasswordAuthenticationToken.unauthenticated(
                credentials.username().trim(), credentials.password());
        setDetails(request, token);
        return getAuthenticationManager().authenticate(token);
    }

    private Credentials read(HttpServletRequest request) {
        try {
            byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
            if (body.length == 0 || body.length > MAX_BODY_BYTES) {
                return null;
            }
            JsonNode node = jsonMapper.readTree(body);
            JsonNode username = node.get("username");
            JsonNode password = node.get("password");
            if (username == null || !username.isString() || password == null || !password.isString()) {
                return null;
            }
            return new Credentials(username.stringValue(), password.stringValue());
        } catch (IOException | JacksonException e) {
            return null;
        }
    }

    private void write(HttpServletResponse response, int status, Object body) {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        try {
            jsonMapper.writeValue(response.getWriter(), body);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
