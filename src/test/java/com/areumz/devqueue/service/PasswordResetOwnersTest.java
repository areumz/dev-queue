package com.areumz.devqueue.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.mail.MailLinks;
import com.areumz.devqueue.mail.MailSender;
import com.areumz.devqueue.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordResetOwnersTest {

    @Test
    void twoVerifiedOwnersOfTheSameEmailGetNoMail() {
        UserRepository userRepository = mock(UserRepository.class);
        TokenService tokenService = mock(TokenService.class);
        MailSender mailSender = mock(MailSender.class);
        User first = new User("alice", "x", "앨리스", Role.BACKEND, null, "a@x.com");
        User second = new User("alice2", "x", "앨리스2", Role.BACKEND, null, "a@x.com");
        when(userRepository.findVerifiedByEmail("a@x.com")).thenReturn(List.of(first, second));
        PasswordResetService service = new PasswordResetService(userRepository, tokenService, mailSender,
                mock(MailLinks.class), mock(PasswordEncoder.class));

        service.requestReset("a@x.com");

        verifyNoInteractions(tokenService, mailSender);
    }
}
