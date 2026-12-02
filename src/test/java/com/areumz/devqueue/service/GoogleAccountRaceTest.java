package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class GoogleAccountRaceTest {

    @Test
    void aSecondSimultaneousFirstLoginAsksToRetry() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.save(any())).thenThrow(new DataIntegrityViolationException("dup"));

        var decision = new GoogleAccountService(userRepository).decide("sub-1", "a@x.com", true, "이름");

        assertThat(decision).isEqualTo(
                new GoogleAccountService.Reject(GoogleAccountService.RejectReason.RETRY));
    }
}
