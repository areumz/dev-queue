package com.areumz.devqueue.config;

import com.areumz.devqueue.auth.GoogleLinkSuccessHandler;
import com.areumz.devqueue.auth.GoogleLoginFailureHandler;
import com.areumz.devqueue.auth.GoogleOidcUserService;
import com.areumz.devqueue.auth.JsonLoginFilter;
import com.areumz.devqueue.auth.LoginAttemptService;
import com.areumz.devqueue.auth.LoginLockFilter;
import com.areumz.devqueue.controller.api.ApiSecurityHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // CSRF 필터, /api/login 필터, /api/logout이 같은 저장소를 써야 토큰 교체가 맞물림
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, GoogleOidcUserService googleUsers,
                                            GoogleLinkSuccessHandler googleSuccess,
                                            GoogleLoginFailureHandler googleFailure,
                                            LoginAttemptService attempts, AuthenticationConfiguration authConfig,
                                            JsonMapper jsonMapper, CsrfTokenRepository csrfTokens) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        RequestMatcher notApi = new NegatedRequestMatcher(api);
        http
            .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
            // 매핑이 하나뿐이거나 맞는 게 없으면 첫 매핑이 기본값이 된다. /api 밖의 기존 동작을 먼저 등록한다.
            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), notApi)
                .defaultAuthenticationEntryPointFor(ApiSecurityHandlers.unauthenticated(), api)
                .defaultAccessDeniedHandlerFor(new AccessDeniedHandlerImpl(), notApi)
                .defaultAccessDeniedHandlerFor(ApiSecurityHandlers.forbidden(), api))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/signup", "/forgot-password", "/reset-password", "/verify-email",
                        "/oauth2/authorization/google", "/login/oauth2/code/google", "/oauth/link", "/privacy",
                        "/api/csrf", "/api/login", "/api/signup",
                        "/api/verify-email", "/api/forgot-password", "/api/reset-password", "/css/**", "/js/**", "/error").permitAll()
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/articles", true)
                .failureUrl("/login?error")
                .permitAll())
            .oauth2Login(oauth -> oauth
                .loginPage("/login")
                // Google 토큰은 세션에만. 로그아웃/탈퇴로 세션이 끊기면 같이 사라짐
                .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                .userInfoEndpoint(userInfo -> userInfo.oidcUserService(googleUsers))
                // 의도 없으면 기존 defaultSuccessUrl("/articles", true)와 같음. 연결 의도가 있으면 /mypage
                .successHandler(googleSuccess)
                .failureHandler(googleFailure))
            .logout(logout -> logout.logoutSuccessUrl("/login"))
            // 빈으로 만들면 서블릿 컨테이너에도 따로 등록되어 CSRF 검사 앞에서 실행된다. 체인 안에서만 new로 만든다.
            .addFilterBefore(new LoginLockFilter(attempts), UsernamePasswordAuthenticationFilter.class)
            // 폼 로그인과 같은 AuthenticationManager(같은 비밀번호 검사·성공 이벤트). CSRF 검사 뒤에서 실행된다
            .addFilterBefore(new JsonLoginFilter(authConfig.getAuthenticationManager(), jsonMapper, attempts,
                    csrfTokens), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
