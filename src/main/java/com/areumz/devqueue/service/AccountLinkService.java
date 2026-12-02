package com.areumz.devqueue.service;

import com.areumz.devqueue.auth.PendingGoogleLink;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountLinkService {

    public enum Result { LINKED, WRONG_PASSWORD, UNAVAILABLE, CONFLICT }

    public record Outcome(Result result, User user) {
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountLinkService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** 지금도 연결할 수 있는 계정(설계 4-1의 3번 조건). */
    public Optional<User> candidate(PendingGoogleLink pending) {
        return userRepository.findById(pending.getLink().userId())
                .filter(user -> user.hasPassword() && user.getGoogleSub() == null
                        && pending.getLink().email().equals(user.getVerifiedEmail()));
    }

    // 일부러 @Transactional을 붙이지 않는다: 저장이 거절되면 그 자리에서 잡아 안내로 바꾼다.
    public Outcome link(PendingGoogleLink pending, String rawPassword) {
        Optional<User> candidate = candidate(pending);
        if (candidate.isEmpty()) {
            return new Outcome(Result.UNAVAILABLE, null);
        }
        User user = candidate.get();
        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return new Outcome(Result.WRONG_PASSWORD, null);
        }
        user.linkGoogle(pending.getLink().googleSub());
        try {
            return new Outcome(Result.LINKED, userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            return new Outcome(Result.CONFLICT, null);
        }
    }
}
