package com.areumz.devqueue.repository.jpa;

import com.areumz.devqueue.domain.UserEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataJpaUserEventRepository extends JpaRepository<UserEvent, Long> {
    List<UserEvent> findByUserIdOrderByIdAsc(Long userId);
}
