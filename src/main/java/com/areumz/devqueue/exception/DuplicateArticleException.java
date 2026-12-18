package com.areumz.devqueue.exception;

public class DuplicateArticleException extends RuntimeException {
    private final Long articleId;

    /** 유니크 제약에 걸린 경우에는 articleId가 null */
    public DuplicateArticleException(Long articleId) {
        super("이미 내 큐에 있는 링크예요");
        this.articleId = articleId;
    }

    public Long getArticleId() {
        return articleId;
    }
}
