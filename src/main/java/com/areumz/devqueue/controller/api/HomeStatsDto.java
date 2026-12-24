package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.service.StatsService.HomeStats;
import java.util.List;

record HomeStatsDto(Totals totals, int streakDays, List<Day> days) {

    record Totals(int articles, int done, int words) {
    }

    record Day(String date, int saved, int done, int newWords) {
    }

    static HomeStatsDto from(HomeStats s) {
        return new HomeStatsDto(
                new Totals(s.totals().articles(), s.totals().done(), s.totals().words()),
                s.streakDays(),
                s.days().stream()
                        .map(d -> new Day(d.date().toString(), d.saved(), d.done(), d.newWords())).toList());
    }
}
