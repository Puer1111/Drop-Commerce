package com.dc.dc.mail.dto;

import com.dc.dc.mail.entity.MailDeliveryStatus;
import com.dc.dc.mail.entity.MailFailureReason;

public record MailDeliveryStatusResponse(
        MailDeliveryStatus status,
        String message,
        MailFailureReason failureReason
) {
}
