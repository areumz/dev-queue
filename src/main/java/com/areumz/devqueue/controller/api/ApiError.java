package com.areumz.devqueue.controller.api;

public record ApiError(String code, String message) {

    public static final ApiError INVALID_REQUEST = new ApiError("INVALID_REQUEST", "요청 형식이 올바르지 않아요");
}
