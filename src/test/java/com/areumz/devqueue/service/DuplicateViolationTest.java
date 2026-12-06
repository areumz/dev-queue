package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.domain.EmailToken;
import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateEmailException;
import com.areumz.devqueue.exception.DuplicateUsernameException;
import com.areumz.devqueue.mail.MailLinks;
import com.areumz.devqueue.mail.MailSender;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

class DuplicateViolationTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);

    @Test
    void signupRaceBecomesDuplicateUsername() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());
        when(userRepository.save(any())).thenThrow(new DataIntegrityViolationException("dup"));
        UserService service = new UserService(userRepository, mock(ArticleRepository.class),
                mock(VocabularyRepository.class), mock(PasswordEncoder.class), tokenService);

        assertThatThrownBy(() -> service.signup("alice", "password123", "앨리스", Role.BACKEND, null, null))
                .isInstanceOf(DuplicateUsernameException.class);
    }

    @Test
    void verificationRaceBecomesDuplicateEmailAndKeepsTheToken() {
        User user = new User("alice", "x", "앨리스", Role.BACKEND, null, "a@x.com");
        LocalDateTime now = LocalDateTime.now();
        EmailToken token = new EmailToken(1L, EmailTokenType.VERIFY_EMAIL, "hash", now.plusHours(1), now);
        when(tokenService.findValid("raw", EmailTokenType.VERIFY_EMAIL)).thenReturn(Optional.of(token));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.findVerifiedByEmail("a@x.com")).thenReturn(List.of());
        when(userRepository.saveAndFlush(user)).thenThrow(new DataIntegrityViolationException("dup"));
        EmailVerificationService service = new EmailVerificationService(mock(UserService.class),
                userRepository, tokenService, mock(MailSender.class), mock(MailLinks.class));

        assertThatThrownBy(() -> service.verify("raw")).isInstanceOf(DuplicateEmailException.class);
        verify(tokenService, never()).consume(any());
    }
}
