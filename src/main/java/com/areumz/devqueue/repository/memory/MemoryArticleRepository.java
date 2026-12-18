package com.areumz.devqueue.repository.memory;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.repository.ArticleRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
@Profile("memory")
public class MemoryArticleRepository implements ArticleRepository {
    private final ConcurrentHashMap<Long, Article> articles = new ConcurrentHashMap<>();

    private final AtomicLong sequence = new AtomicLong(0L);

    @Override
    public Article save(Article article) {
        article.setId(sequence.incrementAndGet());
        articles.put(article.getId(), article);
        return article;
    }

    @Override
    public Article saveAndFlush(Article article) {
        if (article.getId() == null) {
            return save(article);
        }
        articles.put(article.getId(), article);
        return article;
    }

    @Override
    public Optional<Article> findByUserIdAndUrlKey(Long userId, String urlKey) {
        return findByUserId(userId).stream()
                .filter(article -> urlKey.equals(article.getUrlKey()))
                .findFirst();
    }

    @Override
    public Optional<Article> findById(Long id) {
        return Optional.ofNullable(articles.get(id));
    }

    @Override
    public List<Article> findAllById(Collection<Long> ids) {
        return ids.stream().distinct().map(articles::get).filter(Objects::nonNull).toList();
    }

    @Override
    public List<Article> findAll() {
        return new ArrayList<>(articles.values());
    }

    @Override
    public List<Article> findByUserId(Long userId) {
        return articles.values().stream()
                .filter(article -> userId.equals(article.getUserId()))
                .toList();
    }

    @Override
    public List<Article> findByUserIdAndCategory(Long userId, Category category) {
        return findByUserId(userId).stream()
                .filter(article -> article.getCategory() == category)
                .toList();
    }

    @Override
    public void deleteById(Long id) {
        articles.remove(id);
    }

    @Override
    public void deleteByUserId(Long userId) {
        articles.values().removeIf(article -> userId.equals(article.getUserId()));
    }

    public void clearArticles() {
        articles.clear();
    }
}
