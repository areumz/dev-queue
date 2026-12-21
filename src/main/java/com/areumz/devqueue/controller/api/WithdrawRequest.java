package com.areumz.devqueue.controller.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;

/** 비밀번호 계정은 password, 비밀번호 없는 계정은 confirmPhrase. 둘 다 없으면 400. */
public record WithdrawRequest(String password, String confirmPhrase) {

    @JsonIgnore
    @AssertTrue
    public boolean isAnswered() {
        return password != null || confirmPhrase != null;
    }
}
