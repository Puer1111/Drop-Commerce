package com.dc.dc.mail.dto;

public record EmailVerificationResponse(boolean verified, String message) {
}
