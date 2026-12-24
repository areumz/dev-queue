package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.domain.Vocabulary;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VocabularyService {
    public record PopupWord(Vocabulary vocabulary, Article article) {
    }

    public record VocabularyEntry(Vocabulary vocabulary, Article article) {
    }

    private final VocabularyRepository vocabularyRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final UserEventRecorder eventRecorder;

    public VocabularyService(VocabularyRepository vocabularyRepository,
                             ArticleRepository articleRepository,
                             UserRepository userRepository,
                             Clock clock,
                             UserEventRecorder eventRecorder) {
        this.vocabularyRepository = vocabularyRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.eventRecorder = eventRecorder;
    }

    @Transactional
    public Vocabulary addVocabulary(Long articleId, Long userId, String word, String meaning) {
        return addVocabulary(articleId, userId, word, meaning, null);
    }

    @Transactional
    public Vocabulary addVocabulary(Long articleId, Long userId, String word, String meaning,
                                    String contextSentence) {
        findMyArticle(articleId, userId);
        Vocabulary vocabulary = new Vocabulary(word, meaning, articleId, normalize(contextSentence));
        vocabulary.stampCreated(LocalDateTime.now(clock));
        Vocabulary saved = vocabularyRepository.save(vocabulary);
        eventRecorder.record(userId, articleId, UserEventType.WORD_ADDED);
        return saved;
    }

    @Transactional
    public void updateVocabulary(Long id, Long userId, String word, String meaning, String contextSentence) {
        Vocabulary vocabulary = findMyVocabulary(id, userId);
        vocabulary.edit(word, meaning, normalize(contextSentence));
        eventRecorder.record(userId, vocabulary.getArticleId(), UserEventType.WORD_EDITED);
    }

    private static String lower(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }

    private static String normalize(String contextSentence) {
        if (contextSentence == null || contextSentence.isBlank()) {
            return null;
        }
        return contextSentence.strip();
    }

    public List<Vocabulary> findByArticleId(Long articleId, Long userId) {
        findMyArticle(articleId, userId);
        return vocabularyRepository.findByArticleId(articleId);
    }

    @Transactional
    public Long toggleMemorized(Long id, Long userId) {
        Vocabulary vocabulary = findMyVocabulary(id, userId);
        vocabulary.toggleMemorized();
        eventRecorder.record(userId, vocabulary.getArticleId(), vocabulary.isMemorized()
                ? UserEventType.WORD_MEMORIZED : UserEventType.WORD_UNMEMORIZED);
        return vocabulary.getArticleId();
    }

    @Transactional
    public Long deleteVocabulary(Long id, Long userId) {
        Vocabulary vocabulary = findMyVocabulary(id, userId);
        vocabularyRepository.deleteById(id);
        eventRecorder.record(userId, vocabulary.getArticleId(), UserEventType.WORD_DELETED);
        return vocabulary.getArticleId();
    }

    @Transactional
    public void memorize(List<Long> ids, Long userId) {
        List<Long> safeIds = ids == null ? List.of() : ids;
        List<Vocabulary> mine = safeIds.stream().distinct().map(id -> findMyVocabulary(id, userId)).toList();
        mine.stream().filter(v -> !v.isMemorized()).forEach(v -> {
            v.markMemorized();
            eventRecorder.record(userId, v.getArticleId(), UserEventType.WORD_MEMORIZED);
        });
        // 팝업 소진은 확인 버튼 이후에만
        userRepository.findById(userId).orElseThrow(ResourceNotFoundException::new)
                .updatePopupDate(LocalDate.now(clock));
    }

    private Article findMyArticle(Long articleId, Long userId) {
        return articleRepository.findById(articleId)
                .filter(article -> userId.equals(article.getUserId()))
                .orElseThrow(ResourceNotFoundException::new);
    }

    private Vocabulary findMyVocabulary(Long id, Long userId) {
        Vocabulary vocabulary = vocabularyRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        findMyArticle(vocabulary.getArticleId(), userId);
        return vocabulary;
    }

    @Transactional(readOnly = true)
    public List<VocabularyEntry> findMyVocabularies(Long userId, Boolean memorized, String q,
                                                    VocabularySort sort) {
        // 필터·정렬을 자바에서 한다. 한 사람이 수천 건을 넘으면 DB 쿼리로 옮긴다.
        String keyword = q == null ? "" : q.strip().toLowerCase(Locale.ROOT);
        List<Vocabulary> words = vocabularyRepository.findByUserId(userId);
        Map<Long, Article> articles = articleRepository
                .findAllById(words.stream().map(Vocabulary::getArticleId).distinct().toList())
                .stream().collect(Collectors.toMap(Article::getId, Function.identity()));
        Comparator<Vocabulary> order = switch (sort == null ? VocabularySort.NEWEST : sort) {
            case NEWEST -> Comparator.comparing(Vocabulary::getId).reversed();
            case OLDEST -> Comparator.comparing(Vocabulary::getId);
            case ALPHA -> Comparator.comparing((Vocabulary v) -> lower(v.getWord()))
                    .thenComparing(Vocabulary::getId);
        };
        return words.stream()
                .filter(v -> articles.containsKey(v.getArticleId()))
                .filter(v -> memorized == null || v.isMemorized() == memorized)
                .filter(v -> keyword.isEmpty() || lower(v.getWord()).contains(keyword)
                        || lower(v.getMeaning()).contains(keyword))
                .sorted(order)
                .map(v -> new VocabularyEntry(v, articles.get(v.getArticleId())))
                .toList();
    }

    public List<Vocabulary> findUnmemorizedVocabulariesByUserId(Long userId) {
        return new ArrayList<>(vocabularyRepository.findUnmemorizedByUserId(userId));
    }

    public List<Vocabulary> getRandomUnmemorized(Long userId) {
        List<Vocabulary> unmemorized = findUnmemorizedVocabulariesByUserId(userId);
        Collections.shuffle(unmemorized);
        int count = Math.min(3, unmemorized.size());
        return new ArrayList<>(unmemorized.subList(0, count));
    }

    @Transactional(readOnly = true)
    public List<PopupWord> todayPopup(Long userId) {
        List<Vocabulary> words = takeTodayPopupWords(userId);
        if (words.isEmpty()) {
            return List.of();
        }
        Map<Long, Article> articles = articleRepository
                .findAllById(words.stream().map(Vocabulary::getArticleId).distinct().toList())
                .stream().collect(Collectors.toMap(Article::getId, Function.identity()));
        // 단어 조회 후 관련 글이 삭제되었을 수 있으므로, 조회된 글이 존재하는 단어만 반환
        return words.stream()
                .filter(word -> articles.containsKey(word.getArticleId()))
                .map(word -> new PopupWord(word, articles.get(word.getArticleId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Vocabulary> takeTodayPopupWords(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(ResourceNotFoundException::new);
        if (LocalDate.now(clock).equals(user.getLastPopupDate())) {
            return List.of();
        }
        return getRandomUnmemorized(userId);
    }
}
