package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.ReadStatus;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.service.StatsService.DayStat;
import com.areumz.devqueue.service.StatsService.HomeStats;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class StatsServiceTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    ArticleRepository articles = mock(ArticleRepository.class);
    VocabularyRepository vocabularies = mock(VocabularyRepository.class);
    Clock clock = Clock.fixed(LocalDateTime.of(2026, 12, 24, 10, 0).atZone(SEOUL).toInstant(), SEOUL);
    StatsService service = new StatsService(articles, vocabularies, clock);

    List<Article> articleList = new ArrayList<>();
    List<Vocabulary> wordList = new ArrayList<>();

    HomeStats stats() {
        when(articles.findByUserId(1L)).thenReturn(articleList);
        when(vocabularies.findByUserId(1L)).thenReturn(wordList);
        return service.homeStats(1L);
    }

    Article saved(LocalDateTime at) {
        Article a = new Article("t", "https://example.com/" + articleList.size(), Category.AI, "");
        if (at != null) {
            a.stampCreated(at);
        }
        articleList.add(a);
        return a;
    }

    void word(LocalDateTime at) {
        Vocabulary v = new Vocabulary("w", "m", 1L);
        if (at != null) {
            v.stampCreated(at);
        }
        wordList.add(v);
    }

    LocalDateTime day(int daysAgo) {
        return TODAY.minusDays(daysAgo).atTime(12, 0);
    }

    DayStat at(HomeStats s, LocalDate date) {
        return s.days().stream().filter(d -> d.date().equals(date)).findFirst().orElseThrow();
    }

    @Test
    void daysAreThirtyAscendingAndZeroFilled() {
        HomeStats s = stats();
        assertThat(s.days()).hasSize(30);
        assertThat(s.days().get(0).date()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(s.days().get(29).date()).isEqualTo(TODAY);
        assertThat(s.days()).allMatch(d -> d.saved() == 0 && d.done() == 0 && d.newWords() == 0);
        assertThat(s.streakDays()).isZero();
    }

    @Test
    void midnightBoundaryUsesSeoulDate() {
        saved(LocalDateTime.of(2026, 12, 23, 23, 59, 59, 500_000_000));
        saved(LocalDateTime.of(2026, 12, 24, 0, 0, 0));
        HomeStats s = stats();
        assertThat(at(s, LocalDate.of(2026, 12, 23)).saved()).isEqualTo(1);
        assertThat(at(s, TODAY).saved()).isEqualTo(1);
    }

    @Test
    void doneCountsCurrentDoneOnly() {
        Article reverted = saved(day(1));
        reverted.changeStatus(ReadStatus.DONE, day(1));
        reverted.changeStatus(ReadStatus.WAITING, day(1));
        Article again = saved(day(1));
        again.changeStatus(ReadStatus.DONE, day(1));
        again.changeStatus(ReadStatus.WAITING, day(1));
        again.changeStatus(ReadStatus.DONE, day(1));
        Article staleWaiting = saved(day(1));
        ReflectionTestUtils.setField(staleWaiting, "completedAt", day(1));
        HomeStats s = stats();
        assertThat(at(s, TODAY.minusDays(1)).done()).isEqualTo(1);
        assertThat(s.totals().done()).isEqualTo(1);
    }

    @Test
    void legacyNullTimesAreIgnoredButCountedInTotals() {
        Article legacyDone = saved(null);
        legacyDone.changeStatus(ReadStatus.DONE, day(0));
        ReflectionTestUtils.setField(legacyDone, "completedAt", null);
        saved(null);
        word(null);
        HomeStats s = stats();
        assertThat(s.days()).allMatch(d -> d.saved() == 0 && d.done() == 0 && d.newWords() == 0);
        assertThat(s.totals().articles()).isEqualTo(2);
        assertThat(s.totals().words()).isEqualTo(1);
        assertThat(s.totals().done()).isEqualTo(1);
        assertThat(s.streakDays()).isZero();
    }

    @Test
    void streakCountsThroughYesterdayWhenTodayIsEmpty() {
        saved(day(1));
        saved(day(2));
        assertThat(stats().streakDays()).isEqualTo(2);
        saved(day(0));
        assertThat(stats().streakDays()).isEqualTo(3);
        saved(day(4));
        assertThat(stats().streakDays()).isEqualTo(3);
    }

    @Test
    void streakCountsAcrossDifferentActivityKinds() {
        saved(day(0));
        word(day(1));
        saved(day(5)).changeStatus(ReadStatus.DONE, day(2));
        assertThat(stats().streakDays()).isEqualTo(3);
    }

    @Test
    void streakStopsAtLookbackLimit() {
        for (int i = 0; i < 400; i++) {
            word(day(i));
        }
        assertThat(stats().streakDays()).isEqualTo(366);
    }
}
