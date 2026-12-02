package com.areumz.devqueue.exception;

/** The withdrawal confirmation phrase does not match. */
public class WrongConfirmPhraseException extends RuntimeException {

    public WrongConfirmPhraseException() {
        super("'탈퇴합니다'를 정확히 입력해 주세요.");
    }
}
