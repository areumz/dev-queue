package com.areumz.devqueue.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Counts login attempts per username in memory.
 * 서버 한 대 전제, 재시작하면 초기화, 서버가 늘면 공유 저장소로 옮겨야함
 */
@Service
public class LoginAttemptService {
    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(10);
    static final int MAX_ENTRIES = 10_000;

    private static final Pattern NOT_SIGNIFICANT = Pattern.compile("[\\p{M}\\p{Cf}\\p{Cc}]");
    private static final String INVISIBLE_ONLY_KEY = "\u0000";

    private record Attempt(int count, Instant expiresAt) { }

    private final Clock clock;
    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    /** 로그인 허용 여부 판단. true >> 로그인 진행 가능. (허용 여부는 compute 안에서 정해야 동시 요청에도 정확히 5번만 허용됨.) */
    public boolean tryAttempt(String username) {
        String key = normalize(username);
        if (key.isEmpty()) {
            return true;
        }
        Instant now = clock.instant();
        if (!attempts.containsKey(key) && attempts.size() >= MAX_ENTRIES) {
            makeRoom(now);
        }
        // 로그인 횟수 확인 및 갱신
        AtomicBoolean allowed = new AtomicBoolean();
        attempts.compute(key, (k, cur) -> {
            if (cur == null || !now.isBefore(cur.expiresAt())) {
                allowed.set(true);
                return new Attempt(1, now.plus(WINDOW));
            }
            if (cur.count() < MAX_ATTEMPTS) {
                allowed.set(true);
                return new Attempt(cur.count() + 1, now.plus(WINDOW));
            }
            // 거절은 만료 시각을 늘리지 않음
            return cur;
        });
        return allowed.get();
    }

    public void clear(String username) {
        attempts.remove(normalize(username));
    }

    static String normalize(String username) {
        if (username == null || username.trim().isEmpty()) {
            return "";
        }
        // MySQL 콜레이션이 악센트·전각·보이지 않는 문자를 무시하므로 키에서도 없앰
        String key = NOT_SIGNIFICANT.matcher(Normalizer.normalize(username, Normalizer.Form.NFKD))
                .replaceAll("").trim().toLowerCase(Locale.ROOT);
        // 보이지 않는 문자만 있는 이름도 횟수에 넣음(제어문자는 위에서 지워지므로 일반 키와 겹치지 않음)
        return key.isEmpty() ? INVISIBLE_ONLY_KEY : key;
    }

    int size() {
        return attempts.size();
    }

    // 메모리 공간 확보
    private void makeRoom(Instant now) {
        attempts.values().removeIf(a -> !now.isBefore(a.expiresAt()));
        if (attempts.size() >= MAX_ENTRIES) {
            attempts.entrySet().stream()
                    .min(Map.Entry.comparingByValue(Comparator.comparing(Attempt::expiresAt)))
                    .ifPresent(e -> attempts.remove(e.getKey()));
        }
    }
}
