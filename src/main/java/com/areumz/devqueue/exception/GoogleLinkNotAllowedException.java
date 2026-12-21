package com.areumz.devqueue.exception;

/** Google 연결을 시작할 수 없는 계정. code는 API 오류 코드(EMAIL_NOT_VERIFIED, ALREADY_LINKED). */
public class GoogleLinkNotAllowedException extends RuntimeException {
    public static final String EMAIL_NOT_VERIFIED = "EMAIL_NOT_VERIFIED";
    public static final String ALREADY_LINKED = "ALREADY_LINKED";

    private final String code;

    public GoogleLinkNotAllowedException(String code) {
        super(code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
