package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.service.EmailVerificationService.SendResult;

/** status: SENT, SKIPPED, RATE_LIMITED, FAILED */
public record MailResult(String status) {

    public static MailResult from(SendResult result) {
        return new MailResult(result.name());
    }
}
