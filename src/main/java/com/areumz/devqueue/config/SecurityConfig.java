package com.areumz.devqueue.config;

import com.areumz.devqueue.auth.GoogleLoginFailureHandler;
import com.areumz.devqueue.auth.GoogleOidcUserService;
import com.areumz.devqueue.auth.LoginAttemptService;
import com.areumz.devqueue.auth.LoginLockFilter;
import com.areumz.devqueue.controller.api.ApiSecurityHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, GoogleOidcUserService googleUsers,
                                            GoogleLoginFailureHandler googleFailure,
                                            LoginAttemptService attempts) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        RequestMatcher notApi = new NegatedRequestMatcher(api);
        http
            // 매핑이 하나뿐이거나 맞는 게 없으면 첫 매핑이 기본값이 된다. /api 밖의 기존 동작을 먼저 등록한다.
            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), notApi)
                .defaultAuthenticationEntryPointFor(ApiSecurityHandlers.unauthenticated(), api)
                .defaultAccessDeniedHandlerFor(new AccessDeniedHandlerImpl(), notApi)
                .defaultAccessDeniedHandlerFor(ApiSecurityHandlers.forbidden(), api))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/signup", "/forgot-password", "/reset-password", "/verify-email",
                        "/oauth2/authorization/google", "/login/oauth2/code/google", "/oauth/link", "/privacy",
                        "/api/csrf", "/css/**", "/js/**", "/error").permitAll()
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
                .defaultSuccessUrl("/articles", true)
                .failureHandler(googleFailure))
            .logout(logout -> logout.logoutSuccessUrl("/login"))
            // 빈으로 만들면 서블릿 컨테이너에도 따로 등록되어 CSRF 검사 앞에서 실행된다. 체인 안에서만 new로 만든다.
            .addFilterBefore(new LoginLockFilter(attempts), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
