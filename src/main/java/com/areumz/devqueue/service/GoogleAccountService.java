package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** Google이 확인해 준 사람을 우리의 어느 계정으로 볼지 정한다(설계 4-1). */
@Service
public class GoogleAccountService {

    public sealed interface Decision permits Login, Link, Reject {
    }

    public record Login(User user) implements Decision {
    }

    /** 비밀번호를 확인해야 연결할 수 있다. 아직 로그인이 아님. */
    public record Link(Long userId, String googleSub, String email) implements Decision, Serializable {
    }

    public record Reject(String code) implements Decision {
        public static final String EMAIL_UNVERIFIED = "email-unverified";
        public static final String CANNOT_LINK = "cannot-link";
        public static final String RETRY = "retry";
    }

    private static final int MAX_NICKNAME = 255;

    private final UserRepository userRepository;

    public GoogleAccountService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // 일부러 @Transactional을 붙이지 않음: 저장이 거절되면 그 자리에서 잡아 안내로 변환.
    public Decision decide(String sub, String rawEmail, boolean emailVerified, String name) {
        Optional<User> linked = userRepository.findByGoogleSub(sub);
        if (linked.isPresent()) {
            return new Login(linked.get());
        }
        String email = UserService.normalizeEmail(rawEmail);
        if (!emailVerified || email == null) {
            return new Reject(Reject.EMAIL_UNVERIFIED);
        }
        List<User> owners = userRepository.findVerifiedByEmail(email);
        if (owners.size() == 1 && owners.get(0).hasPassword() && owners.get(0).getGoogleSub() == null) {
            return new Link(owners.get(0).getId(), sub, email);
        }
        if (!owners.isEmpty()) {
            return new Reject(Reject.CANNOT_LINK);
        }
        String username = "google_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            return new Login(userRepository.save(User.fromGoogle(username, nicknameFrom(name), email, sub)));
        } catch (DataIntegrityViolationException e) {
            return new Reject(Reject.RETRY);   // 첫 로그인이 동시에 두 번 들어온 경우
        }
    }

    private static String nicknameFrom(String name) {
        if (name == null || name.isBlank()) {
            return "사용자";
        }
        String stripped = name.strip();
        if (stripped.codePointCount(0, stripped.length()) <= MAX_NICKNAME) {
            return stripped;
        }
        return stripped.substring(0, stripped.offsetByCodePoints(0, MAX_NICKNAME));
    }
}
