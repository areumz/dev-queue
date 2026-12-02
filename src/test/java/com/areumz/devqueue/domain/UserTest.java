package com.areumz.devqueue.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserTest {

    private User user() {
        return new User("alice", "x", "앨리스", Role.BACKEND, null, "a@x.com");
    }

    @Test
    void verifyingFillsVerifiedEmail() {
        User user = user();
        assertThat(user.getVerifiedEmail()).isNull();

        user.verifyEmail();

        assertThat(user.getVerifiedEmail()).isEqualTo("a@x.com");
    }

    @Test
    void verifyingWithoutAnEmailIsRejectedAndChangesNothing() {
        User user = new User("bob", "x", "밥", Role.BACKEND, null);

        assertThatThrownBy(user::verifyEmail).isInstanceOf(IllegalStateException.class);

        assertThat(user.isEmailVerified()).isFalse();
        assertThat(user.getVerifiedEmail()).isNull();
    }

    @Test
    void changingTheEmailClearsVerifiedEmail() {
        User user = user();
        user.verifyEmail();

        user.updateProfile("앨리스", Role.BACKEND, null, "new@x.com");

        assertThat(user.getVerifiedEmail()).isNull();
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void keepingTheEmailKeepsVerifiedEmail() {
        User user = user();
        user.verifyEmail();

        user.updateProfile("새 닉네임", Role.BACKEND, null, "a@x.com");

        assertThat(user.getVerifiedEmail()).isEqualTo("a@x.com");
    }
}
