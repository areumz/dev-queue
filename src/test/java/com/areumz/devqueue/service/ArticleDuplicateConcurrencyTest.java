package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 동시 요청을 보려고 일부러 @Transactional을 붙이지 않는다. 사용자를 지우면 FK CASCADE가 글도 지운다. */
@IntegrationTest
class ArticleDuplicateConcurrencyTest {

    private static final int THREADS = 20;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleService articleService;

    private Long userId;

    @AfterEach
    void cleanUp() {
        if (userId != null) {
            userRepository.deleteById(userId);
        }
    }

    @Test
    void concurrentSavesOfOneUrlSucceedOnlyOnce() throws Exception {
        String name = "u" + UUID.randomUUID().toString().substring(0, 12);
        userId = userRepository.save(new User(name, "x", "닉", Role.BACKEND, null)).getId();

        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        int success = 0;
        List<Throwable> failures = new ArrayList<>();
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return articleService.create(userId, "t", "https://example.com/race", Category.AI, "");
                }));
            }
            ready.await();
            go.countDown();
            for (Future<?> future : futures) {
                try {
                    future.get();
                    success++;
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(success).isEqualTo(1);
        assertThat(failures).hasSize(THREADS - 1)
                .allSatisfy(e -> assertThat(e).isInstanceOf(DuplicateArticleException.class));
        assertThat(articleService.findMyArticles(userId, null)).hasSize(1);
    }
}
