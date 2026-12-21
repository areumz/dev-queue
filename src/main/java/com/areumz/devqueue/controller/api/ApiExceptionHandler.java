package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.exception.DuplicateArticleException;
import com.areumz.devqueue.exception.DuplicateEmailException;
import com.areumz.devqueue.exception.DuplicateUsernameException;
import com.areumz.devqueue.exception.GoogleLinkNotAllowedException;
import com.areumz.devqueue.exception.InvalidTokenException;
import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.exception.ResourceNotFoundException;
import com.areumz.devqueue.exception.WrongConfirmPhraseException;
import com.areumz.devqueue.exception.WrongPasswordException;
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

/** 메시지는 고정 문구만 사용 */
// 예외 처리 우선순위 가장 높게 설정 : HTML을 돌려주는 GlobalExceptionHandler보다 먼저 잡아야함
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
        return ApiError.INVALID_REQUEST;
    }

    @ExceptionHandler(DuplicateUsernameException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError duplicateUsername() {
        return new ApiError("DUPLICATE_USERNAME", "이미 사용 중인 아이디예요");
    }

    @ExceptionHandler(DuplicateEmailException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError duplicateEmail() {
        return new ApiError("DUPLICATE_EMAIL", "이미 사용 중인 이메일이에요");
    }

    @ExceptionHandler(InvalidTokenException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidToken() {
        return new ApiError("INVALID_TOKEN", "유효하지 않거나 만료된 링크예요");
    }

    @ExceptionHandler(WrongPasswordException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError wrongPassword() {
        return new ApiError("WRONG_PASSWORD", "비밀번호가 맞지 않아요");
    }

    @ExceptionHandler(WrongConfirmPhraseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError wrongConfirmPhrase() {
        return new ApiError("WRONG_CONFIRM_PHRASE", "확인 문구가 맞지 않아요");
    }

    @ExceptionHandler(GoogleLinkNotAllowedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError googleLinkNotAllowed(GoogleLinkNotAllowedException e) {
        String message = GoogleLinkNotAllowedException.ALREADY_LINKED.equals(e.getCode())
                ? "이미 Google과 연결된 계정이에요" : "이메일을 먼저 인증해 주세요";
        return new ApiError(e.getCode(), message);
    }
}
