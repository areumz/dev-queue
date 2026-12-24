package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.StatsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class StatsApiController {

    private final StatsService statsService;

    public StatsApiController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/stats/home")
    HomeStatsDto home(@AuthenticationPrincipal LoginUser user) {
        return HomeStatsDto.from(statsService.homeStats(user.getId()));
    }
}
