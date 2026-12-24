package com.areumz.devqueue.domain;

import com.areumz.devqueue.url.UrlNormalizer;
import jakarta.persistence.*;
import jakarta.persistence.Column;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_article_user_url_key", columnNames = {"user_id", "url_key"}))
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String url;

    @Column(name = "url_key", nullable = false, length = 512)
    private String urlKey;

    @Enumerated(EnumType.STRING)
    private Category category;

    private String memo;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ReadStatus status = ReadStatus.WAITING;

    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private Long userId;

    protected Article() {
    }

    public Article(String title, String url, Category category, String memo) {
        this.title = title;
        this.url = url;
        this.urlKey = UrlNormalizer.normalize(url);
        this.category = category;
        this.memo = memo;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getUrl() {
        return url;
    }

    public String getUrlKey() {
        return urlKey;
    }

    public Category getCategory() {
        return category;
    }

    public String getMemo() {
        return memo;
    }

    public boolean isRead() {
        return status == ReadStatus.DONE;
    }

    public ReadStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void stampCreated(LocalDateTime now) {
        this.createdAt = now;
    }

    /** 같은 상태면 아무것도 바꾸지 않고 false. */
    public boolean changeStatus(ReadStatus next, LocalDateTime now) {
        if (status == next) {
            return false;
        }
        status = next;
        completedAt = next == ReadStatus.DONE ? now : null;
        return true;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void changeMemo(String memo) {
        this.memo = memo;
    }

    public void changeTitle(String title) {
        this.title = title;
    }
    public void changeUrl(String url) {
        this.urlKey = UrlNormalizer.normalize(url);
        this.url = url;
    }

    public void changeCategory(Category category) {
        this.category = category;
    }
}
