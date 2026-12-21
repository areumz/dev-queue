package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.ApiSessionEnder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LogoutApiController {

    private final ApiSessionEnder sessionEnder;

    public LogoutApiController(ApiSessionEnder sessionEnder) {
        this.sessionEnder = sessionEnder;
    }

    @PostMapping("/api/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        sessionEnder.end(authentication, request, response);
    }
}
