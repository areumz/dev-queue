package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.exception.InvalidTokenException;
import com.areumz.devqueue.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PasswordResetApiController {

    private final PasswordResetService passwordResetService;

    public PasswordResetApiController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    /** 가입 여부를 드러내지 않도록 결과와 상관없이 202. 처리는 비동기. */
    @PostMapping("/api/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgot(@Valid @RequestBody ForgotRequest req) {
        passwordResetService.requestReset(req.email());
    }

    @GetMapping("/api/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void check(@RequestParam(defaultValue = "") String token) {
        if (!passwordResetService.isTokenValid(token)) {
            throw new InvalidTokenException();
        }
    }

    @PostMapping("/api/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@Valid @RequestBody ResetRequest req) {
        passwordResetService.resetPassword(req.token(), req.newPassword());
    }
}
