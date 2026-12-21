package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;

public record MeDto(Long id, String username, String nickname, Role role, String roleDetail, String email,
                    boolean emailVerified, boolean hasPassword, boolean googleLinked) {

    public static MeDto from(User u) {
        return new MeDto(u.getId(), u.getUsername(), u.getNickname(), u.getRole(), u.getRoleDetail(),
                u.getEmail(), u.isEmailVerified(), u.hasPassword(), u.getGoogleSub() != null);
    }
}
