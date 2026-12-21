package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.service.UserService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 부분 수정: null(생략)인 필드는 기존 값 유지, 공백만 있는 nickname·email은 거부 */
public record ProfileRequest(@Size(max = 255) @Pattern(regexp = ".*\\S.*") String nickname, Role role,
                             @Size(max = 255) String roleDetail,
                             @Size(max = 255) @Email @Pattern(regexp = ".*\\S.*") String email) {

    /** 검증 전에 공백 정리. 공백뿐인 값은 그대로 두어 @Pattern이 400으로 거절 */
    public ProfileRequest {
        if (email != null && !email.isBlank()) {
            email = UserService.normalizeEmail(email);
        }
    }
}
