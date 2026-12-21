package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.service.EmailVerificationService;
import com.areumz.devqueue.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SignupApiController {

    private final UserService userService;

    private final EmailVerificationService emailVerificationService;

    public SignupApiController(UserService userService, EmailVerificationService emailVerificationService) {
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
    }

    /** 가입만 한다(로그인하지 않음). 메일이 실패해도 가입은 성공. */
    @PostMapping("/api/signup")
    @ResponseStatus(HttpStatus.CREATED)
    SignupResultDto signup(@Valid @RequestBody SignupRequest req) {
        User saved = userService.signupApi(req.username(), req.password(), req.nickname(), req.role(),
                req.roleDetail(), req.email());
        MailResult mail = MailResult.from(emailVerificationService.sendVerification(saved.getId()));
        return new SignupResultDto(saved.getId(), saved.getUsername(), mail);
    }
}
