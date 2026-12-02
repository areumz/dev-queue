package com.areumz.devqueue.auth;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class LoginUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    public LoginUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .filter(User::hasPassword)   // 비밀번호 없는 계정(SNS 로그인)은 "없는 아이디"와 같은 실패
                .map(LoginUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
    }
}
