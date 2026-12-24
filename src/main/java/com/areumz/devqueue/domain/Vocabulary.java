package com.areumz.devqueue.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
public class Vocabulary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String word;
    private String meaning;
    private boolean memorized;
    private Long articleId;
    // 500은 V10의 칸 길이. 안 적으면 Hibernate가 255로 알고 ddl-auto=update 서버에서 칸을 줄인다
    @Column(length = 500)
    private String contextSentence;
    private LocalDateTime createdAt;

    protected Vocabulary() {
    }

    public Vocabulary(String word, String meaning, Long articleId) {
        this.word = word;
        this.meaning = meaning;
        this.articleId = articleId;
    }

    public Vocabulary(String word, String meaning, Long articleId, String contextSentence) {
        this(word, meaning, articleId);
        this.contextSentence = contextSentence;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getWord() {
        return word;
    }

    public String getMeaning() {
        return meaning;
    }

    public boolean isMemorized() {
        return memorized;
    }

    public Long getArticleId() {
        return articleId;
    }

    public String getContextSentence() {
        return contextSentence;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void stampCreated(LocalDateTime now) {
        this.createdAt = now;
    }

    public void edit(String word, String meaning, String contextSentence) {
        this.word = word;
        this.meaning = meaning;
        this.contextSentence = contextSentence;
    }

    public void markMemorized() {
        this.memorized = true;
    }

    public void toggleMemorized() {
        this.memorized = !this.memorized;
    }
}
