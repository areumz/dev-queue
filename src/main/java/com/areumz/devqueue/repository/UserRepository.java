package com.areumz.devqueue.repository;

import com.areumz.devqueue.domain.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    User save(User user);
    /** 바로 DB에 반영한다. 유니크 제약 위반을 호출한 자리에서 알 수 있다. */
    User saveAndFlush(User user);
    Optional<User> findById(Long id);
    Optional<User> findByUsername(String username);
    Optional<User> findByGoogleSub(String googleSub);
    /** 인증된 이메일만 찾음. 같은 이메일을 가진 미인증 계정은 여러 개일 수 있음. */
    List<User> findVerifiedByEmail(String email);
    List<User> findAll();
    void deleteById(Long id);
}
