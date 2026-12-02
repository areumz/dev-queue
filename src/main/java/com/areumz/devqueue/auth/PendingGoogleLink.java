package com.areumz.devqueue.auth;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/** 연결 대기. 로그인 전 상태라 서버 세션에만 둔다. */
public class PendingGoogleLink implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String SESSION_KEY = "pendingGoogleLink";
    public static final int MAX_ATTEMPTS = 5;
    private static final Duration TTL = Duration.ofMinutes(10);

    private final Long userId;
    private final String googleSub;
    private final String email;
    private final Instant createdAt;
    private final AtomicInteger attempts = new AtomicInteger();

    public PendingGoogleLink(Long userId, String googleSub, String email, Instant createdAt) {
        this.userId = userId;
        this.googleSub = googleSub;
        this.email = email;
        this.createdAt = createdAt;
    }

    public Long getUserId() {
        return userId;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public String getEmail() {
        return email;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(createdAt.plus(TTL));
    }

    /** 시도 횟수를 먼저 올리고 돌려준다. 동시에 여러 번 보내도 5번을 넘기지 못하게. */
    public int nextAttempt() {
        return attempts.incrementAndGet();
    }
}
