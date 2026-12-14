package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateEmailException;
import com.areumz.devqueue.exception.InvalidTokenException;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 동시 요청을 보려고 일부러 @Transactional을 붙이지 않는다. 만든 사용자는 직접 지운다(FK CASCADE가 토큰도 지움). */
@IntegrationTest
class TokenConsumeCommitTest {

    private static final int ROUNDS = 20;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TokenService tokenService;

    @Autowired
    PasswordResetService passwordResetService;

    @Autowired
    EmailVerificationService emailVerificationService;

    @Autowired
    PasswordEncoder passwordEncoder;

    private final List<Long> created = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        created.forEach(userRepository::deleteById);
    }

    private User newUser(String email) {
        String name = "u" + UUID.randomUUID().toString().substring(0, 12);
        User user = userRepository.save(new User(name, passwordEncoder.encode("Old-Pass-1"), "닉",
                Role.BACKEND, null, email));
        created.add(user.getId());
        return user;
    }

    /** 두 작업을 동시에 출발시켜 각각 성공(true)/InvalidToken(false)으로 확인. */
    private int raceTwo(Consumer<Integer> action) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                int idx = i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        go.await();
                        action.accept(idx);
                        success.incrementAndGet();
                    } catch (InvalidTokenException expected) {
                        // 진 쪽
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            ready.await();
            go.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }
        return success.get();
    }

    @Test
    void concurrentResetsOfOneTokenSucceedOnlyOnce() throws Exception {
        String[] passwords = {"Winner-A-1", "Winner-B-1"};
        for (int round = 0; round < ROUNDS; round++) {
            User user = newUser(null);
            String raw = tokenService.issue(user.getId(), EmailTokenType.RESET_PASSWORD).orElseThrow();
            boolean[] won = new boolean[2];

            int success = raceTwo(idx -> {
                passwordResetService.resetPassword(raw, passwords[idx]);
                won[idx] = true;
            });

            assertThat(success).isEqualTo(1);
            String stored = userRepository.findById(user.getId()).orElseThrow().getPassword();
            assertThat(passwordEncoder.matches(won[0] ? passwords[0] : passwords[1], stored)).isTrue();
        }
    }

    @Test
    void concurrentVerificationsOfOneTokenSucceedOnlyOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            User user = newUser(UUID.randomUUID().toString().substring(0, 12) + "@x.com");
            String raw = tokenService.issue(user.getId(), EmailTokenType.VERIFY_EMAIL).orElseThrow();

            int success = raceTwo(idx -> emailVerificationService.verify(raw));

            assertThat(success).isEqualTo(1);
            assertThat(userRepository.findById(user.getId()).orElseThrow().isEmailVerified()).isTrue();
        }
    }

    @Test
    void failedVerificationLeavesTheTokenUsable() {
        String email = UUID.randomUUID().toString().substring(0, 12) + "@x.com";
        User owner = newUser(email);
        owner.verifyEmail();
        userRepository.saveAndFlush(owner);
        User other = newUser(email);
        String raw = tokenService.issue(other.getId(), EmailTokenType.VERIFY_EMAIL).orElseThrow();

        assertThatThrownBy(() -> emailVerificationService.verify(raw)).isInstanceOf(DuplicateEmailException.class);

        // 롤백으로 토큰 소비도 되돌아와야 한다
        assertThat(tokenService.findValid(raw, EmailTokenType.VERIFY_EMAIL)).isPresent();
    }
}
