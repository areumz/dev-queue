package com.areumz.devqueue.repository.jpa;

import com.areumz.devqueue.domain.EmailToken;
import com.areumz.devqueue.domain.EmailTokenType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataJpaEmailTokenRepository extends JpaRepository<EmailToken, Long> {
    Optional<EmailToken> findByTokenHashAndType(String tokenHash, EmailTokenType type);

    List<EmailToken> findByUserIdAndUsedAtIsNull(Long userId);

    long countByUserIdAndTypeAndCreatedAtAfter(Long userId, EmailTokenType type, LocalDateTime since);

    // flush: 앞선 변경을 먼저 DB에 반영, clear: UPDATE가 영속성 컨텍스트를 우회하므로 낡은 엔티티를 버림
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailToken t set t.usedAt = :now where t.tokenHash = :tokenHash and t.type = :type "
            + "and t.usedAt is null and t.expiresAt > :now")
    int markUsedIfOpen(@Param("tokenHash") String tokenHash, @Param("type") EmailTokenType type,
                       @Param("now") LocalDateTime now);

    void deleteByUserId(Long userId);
}
