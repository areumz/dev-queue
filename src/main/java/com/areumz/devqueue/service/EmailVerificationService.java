package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.EmailToken;
import com.areumz.devqueue.domain.EmailTokenType;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateEmailException;
import com.areumz.devqueue.exception.InvalidTokenException;
import com.areumz.devqueue.exception.MailDeliveryException;
import com.areumz.devqueue.mail.MailLinks;
import com.areumz.devqueue.mail.MailSender;
import com.areumz.devqueue.repository.UserRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {

    public enum SendResult { SENT, SKIPPED, RATE_LIMITED, FAILED }

    private static final Logger LOG = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final String SUBJECT = "[DevQueue] 이메일 인증";

    private final UserService userService;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final MailSender mailSender;
    private final MailLinks mailLinks;

    public EmailVerificationService(UserService userService, UserRepository userRepository,
                                    TokenService tokenService, MailSender mailSender, MailLinks mailLinks) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.mailSender = mailSender;
        this.mailLinks = mailLinks;
    }

    /**
     * 인증 메일 발송. (이메일이 없거나 이미 인증됐으면 x).
     * 메일 서버가 실패해도 예외 x(가입·저장은 성공해야 함).
     * 일부러 @Transactional을 붙이지 않는다: 메일 서버를 기다리는 동안 불필요한 DB 커넥션 점유 방지
     */
    public SendResult sendVerification(Long userId) {
        User user = userService.getUser(userId);
        if (user.getEmail() == null || user.isEmailVerified()) {
            return SendResult.SKIPPED;
        }
        Optional<String> rawToken = tokenService.issue(userId, EmailTokenType.VERIFY_EMAIL);
        if (rawToken.isEmpty()) {
            return SendResult.RATE_LIMITED;
        }
        try {
            mailSender.send(user.getEmail(), SUBJECT, body(rawToken.get()));
            return SendResult.SENT;
        } catch (MailDeliveryException e) {
            LOG.warn("verification mail failed: {}",
                    e.getCause().getClass().getSimpleName());
            return SendResult.FAILED;
        }
    }

    /** 링크의 토큰으로 그 사용자의 현재 이메일을 인증. 중복 검사는 여기서. */
    @Transactional
    public void verify(String rawToken) {
        EmailToken token = tokenService.findValid(rawToken, EmailTokenType.VERIFY_EMAIL)
                .orElseThrow(InvalidTokenException::new);
        // 소비가 먼저: UPDATE가 영속성 컨텍스트를 비우므로 사용자는 그 뒤에 읽음
        // 이후 단계가 실패하면 롤백으로 토큰도 쓰지 않은 상태로 돌아옴
        tokenService.consume(token);
        User user = userRepository.findById(token.getUserId()).orElseThrow(InvalidTokenException::new);
        String email = user.getEmail();
        if (email == null) {
            throw new InvalidTokenException();
        }
        boolean takenByAnother = userRepository.findVerifiedByEmail(email).stream()
                .anyMatch(owner -> !owner.getId().equals(user.getId()));
        if (takenByAnother) {
            throw new DuplicateEmailException();
        }
        user.verifyEmail();
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateEmailException();   // 같은 이메일 인증이 동시에 들어온 경우
        }
    }

    /** 확인 화면에 보여줄 계정 이름. 상태를 바꾸지 않음. */
    public String accountLabel(String rawToken) {
        EmailToken token = tokenService.findValid(rawToken, EmailTokenType.VERIFY_EMAIL)
                .orElseThrow(InvalidTokenException::new);
        User user = userRepository.findById(token.getUserId()).orElseThrow(InvalidTokenException::new);
        if (user.getEmail() == null) {
            throw new InvalidTokenException();
        }
        return user.hasPassword() ? user.getUsername() : user.getNickname();
    }

    private String body(String rawToken) {
        return "DevQueue 이메일 인증\n\n"
                + "아래 링크를 열고 '인증하기' 버튼을 눌러 주세요. 링크는 24시간 동안만 쓸 수 있어요.\n\n"
                + mailLinks.verifyEmail(rawToken) + "\n\n"
                + "본인이 요청하지 않았다면 이 메일을 무시해 주세요.";
    }
}
