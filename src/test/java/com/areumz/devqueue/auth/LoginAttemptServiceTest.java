package com.areumz.devqueue.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class LoginAttemptServiceTest {

    /** 테스트에서 시간을 직접 움직이는 시계. */
    private static final class SettableClock extends Clock {
        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));

        void advance(Duration d) {
            now.updateAndGet(i -> i.plus(d));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }

    private final SettableClock clock = new SettableClock();
    private final LoginAttemptService service = new LoginAttemptService(clock);

    private void useFive(String name) {
        for (int i = 0; i < 5; i++) {
            assertThat(service.tryAttempt(name)).isTrue();
        }
    }

    @Test
    void firstFiveAreAllowedSixthIsDenied() {
        useFive("ghost");
        assertThat(service.tryAttempt("ghost")).isFalse();
    }

    @Test
    void clearResetsTheCount() {
        useFive("ghost");
        service.clear(" Ghost ");
        assertThat(service.tryAttempt("ghost")).isTrue();
    }

    @Test
    void lockLastsTenMinutesFromTheLastAllowedAttempt() {
        useFive("ghost");
        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        assertThat(service.tryAttempt("ghost")).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(service.tryAttempt("ghost")).isTrue();
    }

    @Test
    void deniedAttemptsDoNotExtendTheLock() {
        useFive("ghost");
        for (int i = 0; i < 9; i++) {
            clock.advance(Duration.ofMinutes(1));
            assertThat(service.tryAttempt("ghost")).isFalse();
        }
        clock.advance(Duration.ofMinutes(1));
        assertThat(service.tryAttempt("ghost")).isTrue();
    }

    @Test
    void partialAttemptsAreForgottenAfterTenMinutes() {
        for (int i = 0; i < 4; i++) {
            assertThat(service.tryAttempt("ghost")).isTrue();
        }
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        useFive("ghost");
    }

    @Test
    void differentCaseAndWhitespaceShareOneCounter() {
        assertThat(service.tryAttempt("Ghost")).isTrue();
        assertThat(service.tryAttempt("ghost")).isTrue();
        assertThat(service.tryAttempt(" ghost ")).isTrue();
        assertThat(service.tryAttempt("GHOST")).isTrue();
        assertThat(service.tryAttempt("ghost")).isTrue();
        assertThat(service.tryAttempt(" Ghost")).isFalse();
    }

    @Test
    void blankOrNullUsernameIsNeverCountedOrDenied() {
        for (int i = 0; i < 20; i++) {
            assertThat(service.tryAttempt(null)).isTrue();
            assertThat(service.tryAttempt("")).isTrue();
            assertThat(service.tryAttempt("   ")).isTrue();
        }
        assertThat(service.size()).isZero();
    }

    @Test
    void twentyConcurrentAttemptsAllowExactlyFive() throws Exception {
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        try {
            java.util.List<Future<Boolean>> results = new java.util.ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return service.tryAttempt("racer");
                }));
            }
            ready.await();
            go.countDown();
            int allowed = 0;
            for (Future<Boolean> f : results) {
                if (f.get(10, TimeUnit.SECONDS)) {
                    allowed++;
                }
            }
            assertThat(allowed).isEqualTo(5);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void sizeIsCappedAndExpiredEntriesGoFirst() {
        for (int i = 0; i < 100; i++) {
            service.tryAttempt("old" + i);
        }
        clock.advance(Duration.ofMinutes(11));
        for (int i = 0; i < LoginAttemptService.MAX_ENTRIES + 50; i++) {
            service.tryAttempt("user" + i);
            assertThat(service.size()).isLessThanOrEqualTo(LoginAttemptService.MAX_ENTRIES);
        }
    }

    // MySQL 콜레이션이 보이지 않는 문자·악센트·전각을 무시하므로 같은 카운터여야 한다
    @Test
    void invisibleAndEquivalentVariantsShareOneCounter() {
        String[] variants = {"al\u00ADice", "al\u200Bice", "\uFF41lice", "\u00C1LICE", "alice"};
        for (String v : variants) {
            assertThat(service.tryAttempt(v)).isTrue();
        }
        assertThat(service.tryAttempt("al\u00ADice")).isFalse();
    }

    @Test
    void clearWithInvisibleCharsResetsTheSameCounter() {
        useFive("alice");
        service.clear("al\u00ADice");
        assertThat(service.tryAttempt("alice")).isTrue();
    }

    @Test
    void onlyInvisibleCharsUsernameIsCounted() {
        useFive("\u200B");
        assertThat(service.tryAttempt("\u200B\u200B")).isFalse();
    }
}
