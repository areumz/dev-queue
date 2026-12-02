package com.areumz.devqueue.domain;

import static org.assertj.core.api.Assertions.assertThat;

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

    @Test
    void hasPasswordIsFalseOnlyWhenThereIsNone() {
        assertThat(user().hasPassword()).isTrue();
        assertThat(new User("g", null, "구글", null, null).hasPassword()).isFalse();
    }
}
