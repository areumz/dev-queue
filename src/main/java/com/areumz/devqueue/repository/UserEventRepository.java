package com.areumz.devqueue.repository;

import com.areumz.devqueue.domain.UserEvent;

public interface UserEventRepository {
    UserEvent save(UserEvent event);
}
