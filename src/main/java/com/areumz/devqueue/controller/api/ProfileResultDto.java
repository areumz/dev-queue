package com.areumz.devqueue.controller.api;

/** 이메일이 안 바뀌면 mail은 null */
public record ProfileResultDto(boolean emailChanged, MailResult mail) {
}
