package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.EmailVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EmailVerificationApiController {

    record AccountDto(String account) {
    }

    record ResendDto(MailResult mail) {
    }

    private final EmailVerificationService verificationService;

    public EmailVerificationApiController(EmailVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    /** 로그인 없이 열림. 상태를 바꾸지 않음 */
    @GetMapping("/api/verify-email")
    AccountDto confirm(@RequestParam(defaultValue = "") String token) {
        return new AccountDto(verificationService.accountLabel(token));
    }

    @PostMapping("/api/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@Valid @RequestBody TokenRequest req) {
        verificationService.verify(req.token());
    }

    @PostMapping("/api/me/email/resend")
    ResendDto resend(@AuthenticationPrincipal LoginUser loginUser) {
        return new ResendDto(MailResult.from(verificationService.sendVerification(loginUser.getId())));
    }
}
