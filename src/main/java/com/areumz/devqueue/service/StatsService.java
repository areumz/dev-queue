package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.ReadStatus;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private static final int DAYS = 30;
    private static final int STREAK_LOOKBACK_DAYS = 366;

    private final ArticleRepository articleRepository;
    private final VocabularyRepository vocabularyRepository;
    private final Clock clock;

    public StatsService(ArticleRepository articleRepository, VocabularyRepository vocabularyRepository,
                        Clock clock) {
        this.articleRepository = articleRepository;
        this.vocabularyRepository = vocabularyRepository;
        this.clock = clock;
    }

    /**
     * 한 사람의 글·단어를 전부 읽어 자바로 센다. 한 사람이 수천 건을 넘으면 DB 집계로 옮긴다.
     * 저장된 시각이 이미 서울 시각이라 toLocalDate()로 날짜를 나눈다.
     */
    @Transactional(readOnly = true)
    public HomeStats homeStats(Long userId) {
        List<Article> articles = articleRepository.findByUserId(userId);
        List<Vocabulary> words = vocabularyRepository.findByUserId(userId);
        LocalDate today = LocalDate.now(clock);

        Map<LocalDate, Long> saved = countByDay(articles, Article::getCreatedAt, a -> true);
        Map<LocalDate, Long> done = countByDay(articles, Article::getCompletedAt,
                a -> a.getStatus() == ReadStatus.DONE);
        Map<LocalDate, Long> newWords = countByDay(words, Vocabulary::getCreatedAt, w -> true);

        List<DayStat> days = today.minusDays(DAYS - 1L).datesUntil(today.plusDays(1))
                .map(d -> new DayStat(d, count(saved, d), count(done, d), count(newWords, d))).toList();
        int doneTotal = (int) articles.stream().filter(a -> a.getStatus() == ReadStatus.DONE).count();

        return new HomeStats(new Totals(articles.size(), doneTotal, words.size()),
                streak(today, saved, done, newWords), days);
    }

    private int streak(LocalDate today, Map<LocalDate, Long> saved, Map<LocalDate, Long> done,
                       Map<LocalDate, Long> newWords) {
        LocalDate day = active(today, saved, done, newWords) ? today : today.minusDays(1);
        int streak = 0;
        while (streak < STREAK_LOOKBACK_DAYS && active(day, saved, done, newWords)) {
            streak++;
            day = day.minusDays(1);
        }
        return streak;
    }

    private boolean active(LocalDate day, Map<LocalDate, Long> saved, Map<LocalDate, Long> done,
                           Map<LocalDate, Long> newWords) {
        return count(saved, day) + count(done, day) + count(newWords, day) > 0;
    }

    private int count(Map<LocalDate, Long> map, LocalDate day) {
        return map.getOrDefault(day, 0L).intValue();
    }

    private <T> Map<LocalDate, Long> countByDay(List<T> items, Function<T, LocalDateTime> time,
                                                Predicate<T> filter) {
        return items.stream().filter(filter).map(time).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(LocalDateTime::toLocalDate, HashMap::new, Collectors.counting()));
    }

    public record HomeStats(Totals totals, int streakDays, List<DayStat> days) {
    }

    public record Totals(int articles, int done, int words) {
    }

    public record DayStat(LocalDate date, int saved, int done, int newWords) {
    }
}
