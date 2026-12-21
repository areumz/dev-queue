package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateUsernameException;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import com.areumz.devqueue.exception.WrongConfirmPhraseException;
import com.areumz.devqueue.exception.WrongPasswordException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private static final String WITHDRAW_PHRASE = "탈퇴합니다";

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final VocabularyRepository vocabularyRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public UserService(UserRepository userRepository, ArticleRepository articleRepository,
                       VocabularyRepository vocabularyRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.vocabularyRepository = vocabularyRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    /** 이메일 정규화 */
    public static String normalizeEmail(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }

    public User signup(String username, String rawPassword, String nickname,
                       Role role, String roleDetail, String email) {
        // 1. 아이디 중복 체크
        if (userRepository.findByUsername(username).isPresent()) {
            throw new DuplicateUsernameException();
        }

        // 2. 비밀번호 암호화 후 저장. 이메일은 중복을 검사하지 않는다(인증할 때 검사).
        String encodedPassword = passwordEncoder.encode(rawPassword);
        try {
            return userRepository.save(
                    new User(username, encodedPassword, nickname, role, roleDetail, normalizeEmail(email)));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateUsernameException();   // 같은 아이디 가입이 동시에 들어온 경우
        }
    }

    /** API 가입: 아이디는 로그인처럼 trim, 닉네임이 비면 아이디, roleDetail은 ETC일 때만. 이메일 중복은 여기서 알리지 x */
    public User signupApi(String username, String rawPassword, String nickname, Role role, String roleDetail,
                          String email) {
        String name = username.trim();
        String nick = nickname == null || nickname.isBlank() ? name : nickname;
        return signup(name, rawPassword, nick, role, role == Role.ETC ? roleDetail : null, email);
    }

    public User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
    }

    /** 비밀번호가 있는 계정만. 없으면 비밀번호 화면 자체가 없는 것처럼 404. */
    public User requirePasswordUser(Long userId) {
        User user = getUser(userId);
        if (!user.hasPassword()) {
            throw new ResourceNotFoundException();
        }
        return user;
    }

    public record ProfileUpdate(boolean emailChanged, User user) {
    }

    /** 이메일이 바뀌었으면 true. 이메일 중복은 여기서 검사하지 않는다(인증할 때 검사). */
    @Transactional
    public boolean updateProfile(Long userId, String nickname, Role role, String roleDetail, String email) {
        return apply(getUser(userId), nickname, role, roleDetail, email);
    }

    /** 부분 수정(API): null인 값은 기존 값을 유지. role을 안 보내면 roleDetail도 유지. */
    @Transactional
    public ProfileUpdate updateProfilePartial(Long userId, String nickname, Role role, String roleDetail,
                                              String email) {
        User user = getUser(userId);
        Role newRole = role != null ? role : user.getRole();
        String newDetail = role == null || (role == Role.ETC && roleDetail == null) ? user.getRoleDetail() : roleDetail;
        boolean emailChanged = apply(user, nickname != null ? nickname : user.getNickname(), newRole, newDetail,
                email != null ? email : user.getEmail());
        return new ProfileUpdate(emailChanged, user);
    }

    private boolean apply(User user, String nickname, Role role, String roleDetail, String email) {
        boolean emailChanged = user.updateProfile(nickname, role, role == Role.ETC ? roleDetail : null,
                normalizeEmail(email));
        if (emailChanged) {
            // 이전 주소로 보낸 인증 링크와 재설정 링크는 이메일 변경과 같은 트랜잭션에서 함께 죽여야함(사이에 끼어들어 새 주소를 인증하는 경쟁 방지)
            tokenService.invalidateAllOpen(user.getId());
        }
        return emailChanged;
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = requirePasswordUser(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new WrongPasswordException();
        }
        user.changePassword(passwordEncoder.encode(newPassword));
        tokenService.invalidateAllOpen(userId);   // 열려 있는 재설정 링크로 방금 바꾼 비밀번호를 덮어쓰지 못하게
    }

    /** 비밀번호가 있으면 비밀번호로, 없으면 확인 문구로 본인 확인을 한다. */
    @Transactional
    public void withdraw(Long userId, String rawPassword, String confirmPhrase) {
        User user = getUser(userId);
        if (user.hasPassword()) {
            if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
                throw new WrongPasswordException();
            }
        } else if (!WITHDRAW_PHRASE.equals(confirmPhrase.strip())) {
            throw new WrongConfirmPhraseException();
        }
        vocabularyRepository.deleteByUserId(userId);   // 단어 -> 글 -> 토큰 -> 계정 순서
        articleRepository.deleteByUserId(userId);
        tokenService.deleteAllOf(userId);
        userRepository.deleteById(userId);
    }
}
