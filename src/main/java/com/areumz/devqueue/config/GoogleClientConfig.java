package com.areumz.devqueue.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Google client id/secret이 실제로 들어왔는지 확인한다. 없으면 앱이 시작되지 않는다. */
@Configuration
public class GoogleClientConfig {

    @Bean
    InitializingBean googleClientCheck(
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret) {
        return () -> {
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
