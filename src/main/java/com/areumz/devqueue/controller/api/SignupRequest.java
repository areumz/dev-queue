package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.service.UserService;
import com.areumz.devqueue.validation.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 가입 입력. SignupForm과 같은 규칙. nickname은 없거나 비면 username을 쓴다. */
public record SignupRequest(@NotBlank @Size(max = 255) String username,
                            @ValidPassword @NotBlank String password,
                            @NotBlank @Size(max = 255) @Email String email,
                            @Size(max = 255) String nickname, Role role,
                            @Size(max = 255) String roleDetail) {

    /** @Email은 앞뒤 공백을 거절하므로 검증 전에 정리(SignupForm과 동일). 공백뿐이면 null이라 @NotBlank가 거절. */
    public SignupRequest {
        email = UserService.normalizeEmail(email);
    }
}
