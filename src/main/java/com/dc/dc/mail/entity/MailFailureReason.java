package com.dc.dc.mail.entity;

import lombok.Getter;

@Getter
public enum MailFailureReason {
    SMTP_AUTHENTICATION_FAILED("메일 서버 인증에 실패했습니다. 잠시 후 다시 시도해 주세요."),
    SMTP_SEND_FAILED("메일 서버가 인증 메일을 보내지 못했습니다. 잠시 후 다시 시도해 주세요."),
    EXECUTOR_REJECTED("메일 발송 요청이 몰리고 있습니다. 잠시 후 다시 시도해 주세요."),
    UNEXPECTED_FAILURE("메일 발송 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");

    private final String userMessage;

    MailFailureReason(String userMessage) {
        this.userMessage = userMessage;
    }

}
