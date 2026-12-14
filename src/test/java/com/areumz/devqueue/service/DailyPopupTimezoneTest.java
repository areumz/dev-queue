package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.support.IntegrationTest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class DailyPopupTimezoneTest {

    @Autowired
    UserRepository userRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    VocabularyRepository vocabularyRepository;

    @Test
    void dayChangesAtKoreanMidnight() {
        VocabularyService vocabularyService = serviceAt("2026-11-14T15:30:00Z");
        User alice = aliceWithWord(LocalDate.of(2026, 11, 14));

        List<Vocabulary> words = vocabularyService.takeTodayPopupWords(alice.getId());

        assertThat(words).hasSize(1);
        // 보여 주기만 하고 날짜는 건드리지 않는다
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate())
                .isEqualTo(LocalDate.of(2026, 11, 14));
    }

    @Test
    void confirmAfterKoreanMidnightStampsTheNewDay() {
        VocabularyService vocabularyService = serviceAt("2026-11-14T15:30:00Z");
        User alice = aliceWithWord(LocalDate.of(2026, 11, 14));

        vocabularyService.memorize(List.of(), alice.getId());

        assertThat(userRepository.findById(alice.getId()).orElseThrow().getLastPopupDate())
                .isEqualTo(LocalDate.of(2026, 11, 15));
    }

    private VocabularyService serviceAt(String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneId.of("Asia/Seoul"));
        return new VocabularyService(vocabularyRepository, articleRepository, userRepository, clock,
                mock(UserEventRecorder.class));
    }

    private User aliceWithWord(LocalDate lastPopupDate) {
        User alice = new User("alice", "x", "앨리스", Role.BACKEND, null);
        alice.updatePopupDate(lastPopupDate);
        userRepository.save(alice);
        Article a = new Article("글", "https://example.com", Category.AI, "");
        a.setUserId(alice.getId());
        articleRepository.save(a);
        vocabularyRepository.save(new Vocabulary("idempotent", "멱등", a.getId()));
        return alice;
    }
}
