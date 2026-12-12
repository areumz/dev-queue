package com.areumz.devqueue.repository.jpa;

import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.repository.UserEventRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("jpa")
public class JpaUserEventRepository implements UserEventRepository {
    private final SpringDataJpaUserEventRepository springDataJpaUserEventRepository;

    public JpaUserEventRepository(SpringDataJpaUserEventRepository springDataJpaUserEventRepository) {
        this.springDataJpaUserEventRepository = springDataJpaUserEventRepository;
    }

    @Override
    public UserEvent save(UserEvent event) {
        return springDataJpaUserEventRepository.save(event);
    }
}
