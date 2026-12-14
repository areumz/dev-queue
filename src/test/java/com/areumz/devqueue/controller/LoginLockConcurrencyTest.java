package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.areumz.devqueue.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

// @Transactional을 붙이지 않는다: 스레드마다 요청이 따로 돌아야 한다. 없는 아이디라 DB에 쓰지 않는다.
@IntegrationTest
class LoginLockConcurrencyTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void twentyConcurrentLoginPostsLetAtMostFivePass() throws Exception {
        String name = "racer-" + UUID.randomUUID();
        int n = 20;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(post("/login").with(csrf())
                                    .param("username", name).param("password", "x"))
                            .andReturn().getResponse().getRedirectedUrl();
                }));
            }
            start.countDown();
            int locked = 0;
            int passed = 0;
            for (Future<String> f : results) {
                String url = f.get();
                if ("/login?locked".equals(url)) {
                    locked++;
                } else {
                    assertThat(url).isEqualTo("/login?error");
                    passed++;
                }
            }
            assertThat(passed).isEqualTo(5);
            assertThat(locked).isEqualTo(15);
        } finally {
            pool.shutdownNow();
        }
    }
}
