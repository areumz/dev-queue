package com.areumz.devqueue.exception;

/** 같은 사용자의 큐에 url_key가 같은 글이 이미 있다. */
public class DuplicateArticleException extends RuntimeException {
    private final Long articleId;

    /** 동시 저장에 져서 유니크 제약에 걸린 경우에는 articleId가 null이다. */
    public DuplicateArticleException(Long articleId) {
        super("이미 내 큐에 있는 링크예요");
        this.articleId = articleId;
    }

    public Long getArticleId() {
        return articleId;
    }
}
