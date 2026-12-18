package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 메시지는 고정 문구만 쓴다. 예외 메시지를 그대로 내보내면 내부 정보가 샌다. */
// HTML을 돌려주는 GlobalExceptionHandler보다 먼저 잡아야 한다
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.areumz.devqueue.controller.api")
public class ApiExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError notFound() {
        return new ApiError("NOT_FOUND", "찾을 수 없어요");
    }

    @ExceptionHandler(InvalidUrlException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidUrl() {
        return new ApiError("INVALID_URL", "http 또는 https 링크를 입력해 주세요");
    }

    @ExceptionHandler(DuplicateArticleException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public DuplicateArticleError duplicate(DuplicateArticleException e) {
        return new DuplicateArticleError("DUPLICATE_ARTICLE", "이미 내 큐에 있는 링크예요", e.getArticleId());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidRequest() {
        return new ApiError("INVALID_REQUEST", "요청 형식이 올바르지 않아요");
    }
}
