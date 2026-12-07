package com.dc.dc.mail.dto;

public record EmailVerificationConfirmRequest(String email, String code, String requestId) {
}
