package com.areumz.devqueue.repository;

import com.areumz.devqueue.domain.EmailToken;
import com.areumz.devqueue.domain.EmailTokenType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailTokenRepository {
    EmailToken save(EmailToken token);

    Optional<EmailToken> findByTokenHashAndType(String tokenHash, EmailTokenType type);

    /** 미사용 토큰 (만료 여부는 상관x). */
    List<EmailToken> findOpenByUserId(Long userId);

    /** since 이후에 만들어진 토큰 수(썼든 안 썼든 카운트). */
    long countCreatedSince(Long userId, EmailTokenType type, LocalDateTime since);

    /**
     * 열린 토큰(해시 및 종류 일치, 사용 전, 만료 전)이면 쓴 것으로 바꾸고 1, 아니면 0.
     * 동시 요청 중 하나만 성공
     */
    int markUsedIfOpen(String tokenHash, EmailTokenType type, LocalDateTime now);

    /** 탈퇴할 때 그 사용자의 토큰을 모두 삭제. */
    void deleteByUserId(Long userId);
}
