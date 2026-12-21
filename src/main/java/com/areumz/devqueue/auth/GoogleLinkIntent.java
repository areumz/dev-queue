package com.areumz.devqueue.auth;

import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** 로그인한 사용자가 마이페이지에서 시작한 Google 연결. 서버 세션에만 둠. */
public record GoogleLinkIntent(Long userId, Instant createdAt) implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String SESSION_KEY = "googleLinkIntent";
    private static final Duration TTL = Duration.ofMinutes(10);

    public boolean isExpired(Clock clock) {
        return !clock.instant().isBefore(createdAt.plus(TTL));
    }
}
