package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeApiController {

    record MeResponse(Long id, String username, String nickname) {
    }

    @GetMapping("/api/me")
    MeResponse me(@AuthenticationPrincipal LoginUser user) {
        return new MeResponse(user.getId(), user.getUsername(), user.getNickname());
    }
}
