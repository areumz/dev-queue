package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.GoogleLinkNotAllowedException;
import com.areumz.devqueue.exception.ResourceNotFoundException;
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

    public record Reject(String code) implements Decision, LinkResult {
        public static final String EMAIL_UNVERIFIED = "email-unverified";
        public static final String CANNOT_LINK = "cannot-link";
        public static final String RETRY = "retry";
        public static final String EMAIL_MISMATCH = "email-mismatch";
        public static final String ALREADY_LINKED = "already-linked";
        public static final String EXPIRED = "expired";
        public static final String FAILED = "failed";
    }

    /** 로그인한 사용자가 마이페이지에서 시작한 연결의 결과. */
    public sealed interface LinkResult permits Linked, Reject {
    }

    public record Linked(User user) implements LinkResult {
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

    /** 마이페이지에서 연결을 시작할 수 있는지 미리 확인 */
    public void checkLinkable(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(ResourceNotFoundException::new);
        if (user.getGoogleSub() != null) {
            throw new GoogleLinkNotAllowedException(GoogleLinkNotAllowedException.ALREADY_LINKED);
        }
        if (user.getVerifiedEmail() == null) {
            throw new GoogleLinkNotAllowedException(GoogleLinkNotAllowedException.EMAIL_NOT_VERIFIED);
        }
    }

    /** 로그인한 사용자 계정에 Google 연결. Google 이메일이 계정의 인증된 이메일과 같을 때만. */
    // decide와 같은 이유로 @Transactional x
    public LinkResult linkToExisting(Long userId, String sub, String rawEmail, boolean emailVerified) {
        String email = UserService.normalizeEmail(rawEmail);
        if (!emailVerified || email == null) {
            return new Reject(Reject.EMAIL_UNVERIFIED);
        }
        Optional<User> found = userRepository.findById(userId);
        if (found.isEmpty()) {
            return new Reject(Reject.FAILED);
        }
        User user = found.get();
        if (!email.equals(user.getVerifiedEmail())) {
            return new Reject(Reject.EMAIL_MISMATCH);
        }
        if (user.getGoogleSub() != null || userRepository.findByGoogleSub(sub).isPresent()) {
            return new Reject(Reject.ALREADY_LINKED);
        }
        user.linkGoogle(sub);
        try {
            return new Linked(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            return new Reject(Reject.RETRY);   // 같은 sub 연결이 동시에 들어온 경우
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
