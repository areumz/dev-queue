package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.repository.UserEventRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 사용자 행동 기록. (호출한 서비스의 트랜잭션에 묶이므로 트랜잭션 밖에서 부르면 실패) */
@Service
public class UserEventRecorder {

    private final UserEventRepository repository;
    private final Clock clock;

    public UserEventRecorder(UserEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long userId, Long articleId, UserEventType type) {
        repository.save(new UserEvent(userId, articleId, type, LocalDateTime.now(clock)));
    }
}
