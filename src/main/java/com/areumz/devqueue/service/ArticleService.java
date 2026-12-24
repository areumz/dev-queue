package com.areumz.devqueue.service;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.ReadStatus;
import com.areumz.devqueue.domain.UserEventType;
import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import com.areumz.devqueue.repository.ArticleRepository;
import com.areumz.devqueue.repository.VocabularyRepository;
import com.areumz.devqueue.url.UrlNormalizer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class ArticleService {
    private final ArticleRepository articleRepository;
    private final VocabularyRepository vocabularyRepository;
    private final UserEventRecorder eventRecorder;
    private final Clock clock;

    public ArticleService(ArticleRepository articleRepository, VocabularyRepository vocabularyRepository,
                          UserEventRecorder eventRecorder, Clock clock) {
        this.articleRepository = articleRepository;
        this.vocabularyRepository = vocabularyRepository;
        this.eventRecorder = eventRecorder;
        this.clock = clock;
    }

    public Article findMyArticle(Long id, Long userId) {
        return articleRepository.findById(id)
                .filter(article -> userId.equals(article.getUserId()))
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Transactional
    public Article create(Long userId, String title, String url, Category category, String memo) {
        String stripped = requireHttpUrl(url);
        Article article = new Article(title, stripped, category, memo);
        article.setUserId(userId);
        article.stampCreated(LocalDateTime.now(clock));
        articleRepository.findByUserIdAndUrlKey(userId, article.getUrlKey()).ifPresent(existing -> {
            throw new DuplicateArticleException(existing.getId());
        });
        Article saved = saveAndFlush(article);
        eventRecorder.record(userId, saved.getId(), UserEventType.ARTICLE_SAVED);
        return saved;
    }

    @Transactional
    public Article viewArticle(Long id, Long userId) {
        Article article = findMyArticle(id, userId);
        eventRecorder.record(userId, id, UserEventType.ARTICLE_VIEWED);
        return article;
    }

    @Transactional
    public void updateMemo(Long id, Long userId, String memo) {
        findMyArticle(id, userId).changeMemo(memo);
        eventRecorder.record(userId, id, UserEventType.MEMO_UPDATED);
    }

    @Transactional
    public void toggleRead(Long id, Long userId) {
        ReadStatus current = findMyArticle(id, userId).getStatus();
        changeStatus(id, userId, current == ReadStatus.DONE ? ReadStatus.WAITING : ReadStatus.DONE);
    }

    @Transactional
    public void changeStatus(Long id, Long userId, ReadStatus status) {
        Article article = findMyArticle(id, userId);
        if (!article.changeStatus(status, LocalDateTime.now(clock))) {
            return;
        }
        eventRecorder.record(userId, id, switch (status) {
            case DONE -> UserEventType.ARTICLE_MARKED_READ;
            case WAITING -> UserEventType.ARTICLE_MARKED_UNREAD;
            case IN_PROGRESS -> UserEventType.ARTICLE_MARKED_IN_PROGRESS;
        });
    }

    public List<Article> findMyArticles(Long userId, Category category) {
        return category == null
                ? articleRepository.findByUserId(userId)
                : articleRepository.findByUserIdAndCategory(userId, category);
    }

    public List<Article> findMyArticlesRecentFirst(Long userId, Category category) {
        return findMyArticles(userId, category).stream()
                .sorted(Comparator.comparing(Article::getId).reversed()).toList();
    }

    @Transactional
    public void updateArticle(Long id, Long userId, String title, String url, Category category) {
        Article article = findMyArticle(id, userId);
        String stripped = requireHttpUrl(url);
        // 바꾼 뒤에 조회하면 auto flush가 먼저 제약에 걸린다
        articleRepository.findByUserIdAndUrlKey(userId, UrlNormalizer.normalize(stripped))
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateArticleException(existing.getId());
                });
        article.changeTitle(title);
        article.changeUrl(stripped);
        article.changeCategory(category);
        saveAndFlush(article);
        eventRecorder.record(userId, id, UserEventType.ARTICLE_EDITED);
    }

    @Transactional
    public void deleteArticle(Long id, Long userId) {
        Long articleId = findMyArticle(id, userId).getId();
        vocabularyRepository.deleteByArticleId(articleId);
        articleRepository.deleteById(articleId);
        eventRecorder.record(userId, articleId, UserEventType.ARTICLE_DELETED);
    }

    public Optional<Article> findMyByUrl(Long userId, String url) {
        return articleRepository.findByUserIdAndUrlKey(userId, UrlNormalizer.normalize(requireHttpUrl(url)));
    }

    // 조회를 통과한 동시 요청은 DB 제약이 막는다. 다른 제약 위반은 가리지 않는다
    private Article saveAndFlush(Article article) {
        try {
            return articleRepository.saveAndFlush(article);
        } catch (DataIntegrityViolationException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause.getMessage() != null && cause.getMessage().contains("uk_article_user_url_key")) {
                    throw new DuplicateArticleException(null);
                }
            }
            throw e;
        }
    }

    private static String requireHttpUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new InvalidUrlException();
        }
        String url = rawUrl.strip();
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            boolean httpScheme = scheme != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
            if (!httpScheme || uri.getHost() == null) {
                throw new InvalidUrlException();
            }
            return url;
        } catch (URISyntaxException e) {
            throw new InvalidUrlException();
        }
    }
}
