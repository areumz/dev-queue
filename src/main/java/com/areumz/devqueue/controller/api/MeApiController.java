package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.auth.LoginUserRefresher;
import com.areumz.devqueue.service.EmailVerificationService;
import com.areumz.devqueue.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeApiController {

    private final UserService userService;

    private final LoginUserRefresher loginUserRefresher;

    private final EmailVerificationService emailVerificationService;

    public MeApiController(UserService userService, LoginUserRefresher loginUserRefresher,
                           EmailVerificationService emailVerificationService) {
        this.userService = userService;
        this.loginUserRefresher = loginUserRefresher;
        this.emailVerificationService = emailVerificationService;
    }

    @GetMapping("/api/me")
    MeDto me(@AuthenticationPrincipal LoginUser loginUser) {
        return MeDto.from(userService.getUser(loginUser.getId()));
    }

    @PutMapping("/api/me")
    ProfileResultDto update(@Valid @RequestBody ProfileRequest req, @AuthenticationPrincipal LoginUser loginUser,
                            HttpServletRequest request, HttpServletResponse response) {
        Long id = loginUser.getId();
        UserService.ProfileUpdate result = userService.updateProfilePartial(id, req.nickname(), req.role(),
                req.roleDetail(), req.email());
        loginUserRefresher.refresh(result.user(), request, response);
        boolean emailChanged = result.emailChanged();
        MailResult mail = emailChanged ? MailResult.from(emailVerificationService.sendVerification(id)) : null;
        return new ProfileResultDto(emailChanged, mail);
    }
}
