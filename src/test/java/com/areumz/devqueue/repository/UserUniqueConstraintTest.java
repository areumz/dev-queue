package com.areumz.devqueue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class UserUniqueConstraintTest {

    @Autowired
    UserRepository userRepository;

    private User user(String username, String email) {
        return new User(username, "x", username, Role.BACKEND, null, email);
    }

    @Test
    void sameUsernameIsRejected() {
        userRepository.saveAndFlush(user("alice", null));

        assertThatThrownBy(() -> userRepository.saveAndFlush(user("alice", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameVerifiedEmailIsRejected() {
        User first = user("alice", "a@x.com");
        first.verifyEmail();
        userRepository.saveAndFlush(first);
        User second = user("bob", "a@x.com");
        second.verifyEmail();

        assertThatThrownBy(() -> userRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameGoogleSubIsRejected() {
        User first = user("alice", null);
        first.linkGoogle("sub-1");
        userRepository.saveAndFlush(first);
        User second = user("bob", null);
        second.linkGoogle("sub-1");

        assertThatThrownBy(() -> userRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void manyUnverifiedAccountsWithoutGoogleAreAllowed() {
        userRepository.saveAndFlush(user("alice", "a@x.com"));
        userRepository.saveAndFlush(user("bob", "a@x.com"));

        assertThat(userRepository.findByUsername("bob")).isPresent();
    }
}
