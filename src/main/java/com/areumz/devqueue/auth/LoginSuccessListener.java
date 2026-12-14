package com.areumz.devqueue.auth;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/** 폼 로그인 성공 시 시도 횟수를 지움. Google 로그인 성공 이벤트는 무시. */
@Component
public class LoginSuccessListener {
    private final LoginAttemptService attempts;

    public LoginSuccessListener(LoginAttemptService attempts) {
        this.attempts = attempts;
    }

    @EventListener
    public void on(AuthenticationSuccessEvent e) {
        if (e.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            attempts.clear(e.getAuthentication().getName());
        }
    }
}
