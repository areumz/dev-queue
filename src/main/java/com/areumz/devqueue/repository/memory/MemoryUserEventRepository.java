package com.areumz.devqueue.repository.memory;

import com.areumz.devqueue.domain.UserEvent;
import com.areumz.devqueue.repository.UserEventRepository;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("memory")
public class MemoryUserEventRepository implements UserEventRepository {
    private final List<UserEvent> events = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0L);

    @Override
    public UserEvent save(UserEvent event) {
        if (event.getId() == null) {
            event.setId(sequence.incrementAndGet());
            events.add(event);
        }
        return event;
    }
}
