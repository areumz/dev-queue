package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.support.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;

/** No test transaction here: the service's own transaction must roll back for real. */
@IntegrationTest
class UserEventAtomicityTest {

    @MockitoSpyBean
    UserEventRecorder recorder;

    @Autowired
    ArticleService articleService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    User user;

    @AfterEach
    void cleanUp() {
        if (user != null) {
            userRepository.deleteById(user.getId()); // FK CASCADE removes the rest
        }
    }

    @Test
    void failedRecordRollsBackTheArticle() {
        user = userRepository.save(new User("atomic", "x", "원자", Role.BACKEND, null));
        // the spy sits behind the transaction proxy, so stub the target to avoid the MANDATORY check
        doThrow(new RuntimeException("x")).when(AopTestUtils.<UserEventRecorder>getUltimateTargetObject(recorder))
                .record(any(), any(), any());

        assertThatThrownBy(() ->
                articleService.create(user.getId(), "t", "https://example.com", Category.AI, "m"))
                .isInstanceOf(RuntimeException.class).hasMessage("x");

        assertThat(articleRepository.findByUserId(user.getId())).isEmpty();
    }
}
