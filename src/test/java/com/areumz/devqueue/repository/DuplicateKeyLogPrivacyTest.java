package com.areumz.devqueue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

/** 유니크 제약 위반 때 MySQL 오류 문구("Duplicate entry '값'")가 로그에 남지 않아야 한다. */
@IntegrationTest
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class DuplicateKeyLogPrivacyTest {

    @Autowired
    UserRepository userRepository;

    @Test
    void duplicateVerifiedEmailIsNotLogged(CapturedOutput output) {
        userRepository.saveAndFlush(User.fromGoogle("alice", "a", "private@x.com", "sub-a"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(
                User.fromGoogle("bob", "b", "private@x.com", "sub-b")))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(output.getAll()).doesNotContain("private@x.com");
    }

    @Test
    void duplicateGoogleSubIsNotLogged(CapturedOutput output) {
        userRepository.saveAndFlush(User.fromGoogle("alice", "a", "a@x.com", "private-sub"));

        assertThatThrownBy(() -> userRepository.save(
                User.fromGoogle("bob", "b", "b@x.com", "private-sub")))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(output.getAll()).doesNotContain("private-sub");
    }
}
