package com.areumz.devqueue.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Google 로그인 설정 확인. client id/secret이 없거나 app.base-url이 "/"로 끝나면 앱이 시작되지 않음 */
@Configuration
public class GoogleClientConfig {

    @Bean
    InitializingBean googleClientCheck(
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret,
            @Value("${app.base-url}") String baseUrl) {
        return () -> {
            // 끝의 "/"는 리디렉션 주소를 "//login/..."으로 만들어 Google 로그인이 실패하게 됨
            if (baseUrl.endsWith("/")) {
                throw new IllegalStateException("app.base-url은 \"/\"로 끝나면 안 됩니다.");
            }
            requireValue("client-id", clientId);
            requireValue("client-secret", clientSecret);
        };
    }

    private static void requireValue(String name, String value) {
        if (value.isBlank() || value.startsWith("${")) {
            throw new IllegalStateException(
                    "spring.security.oauth2.client.registration.google." + name + " 값이 필요합니다.");
        }
    }
}
