package com.areumz.devqueue.controller.api;

public record DuplicateArticleError(String code, String message, Long articleId) {
}
