package com.areumz.devqueue.controller;

import java.util.Map;
import java.util.Optional;

/** /login?google=코드 를 사용자 문구로 바꾼다. 모르는 코드는 아무것도 보여주지 않는다. */
final class GoogleLoginMessages {

    private static final Map<String, String> MESSAGES = Map.of(
            "email-unverified", "Google에서 이메일이 확인되지 않은 계정은 사용할 수 없어요.",
            "cannot-link", "이 이메일의 계정에는 Google을 연결할 수 없어요. 아이디로 로그인해 주세요.",
            "retry", "다시 시도해 주세요.",
            "failed", "Google 로그인에 실패했어요. 다시 시도해 주세요.",
            "expired", "연결 시간이 지났어요. Google 로그인을 다시 해 주세요.",
            "too-many", "비밀번호를 여러 번 틀려 연결이 취소됐어요. Google 로그인을 다시 해 주세요.");

    private GoogleLoginMessages() {
    }

    static Optional<String> of(String code) {
        return Optional.ofNullable(code).map(MESSAGES::get);
    }
}
