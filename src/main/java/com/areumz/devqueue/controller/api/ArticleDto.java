package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Article;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.domain.ReadStatus;
import java.time.LocalDateTime;

public record ArticleDto(Long id, String title, String url, CategoryDto category, String memo, ReadStatus status,
                         LocalDateTime createdAt) {

    public record CategoryDto(String code, String label) {
        static CategoryDto from(Category category) {
            return new CategoryDto(category.name(), category.getLabel());
        }
    }

    public static ArticleDto from(Article article) {
        return new ArticleDto(article.getId(), article.getTitle(), article.getUrl(),
                CategoryDto.from(article.getCategory()), article.getMemo(), article.getStatus(), article.getCreatedAt());
    }
}
