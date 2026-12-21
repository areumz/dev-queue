package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.service.UserService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotRequest(@NotBlank @Size(max = 255) @Email String email) {

    /** ForgotPasswordForm과 같이 검증 전에 정리. 공백뿐이면 null이라 @NotBlank가 거절. */
    public ForgotRequest {
        email = UserService.normalizeEmail(email);
    }
}
