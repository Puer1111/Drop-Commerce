package com.dc.dc.mail.dto;

import com.dc.dc.mail.entity.MailDeliveryStatus;

public record MailDeliveryRequestResponse(String requestId, MailDeliveryStatus status, String message) {
}
