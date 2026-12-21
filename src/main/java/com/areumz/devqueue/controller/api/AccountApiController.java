package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.ApiSessionEnder;
import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountApiController {

    private final UserService userService;

    private final ApiSessionEnder sessionEnder;

    public AccountApiController(UserService userService, ApiSessionEnder sessionEnder) {
        this.userService = userService;
        this.sessionEnder = sessionEnder;
    }

    @PutMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody PasswordChangeRequest req, @AuthenticationPrincipal LoginUser loginUser,
                        HttpServletRequest request) {
        userService.changePassword(loginUser.getId(), req.currentPassword(), req.newPassword());
        request.changeSessionId();   // MyPageController와 동일: 현재 브라우저 세션 ID만 새로 발급
    }

    @PostMapping("/api/me/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@Valid @RequestBody WithdrawRequest req, @AuthenticationPrincipal LoginUser loginUser,
                  Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        userService.withdraw(loginUser.getId(), req.password() == null ? "" : req.password(),
                req.confirmPhrase() == null ? "" : req.confirmPhrase());
        sessionEnder.end(authentication, request, response);
    }
}
