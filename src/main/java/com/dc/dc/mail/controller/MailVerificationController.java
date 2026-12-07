package com.dc.dc.mail.controller;

import com.dc.dc.mail.dto.EmailVerificationConfirmRequest;
import com.dc.dc.mail.dto.EmailVerificationRequest;
import com.dc.dc.mail.dto.EmailVerificationResponse;
import com.dc.dc.mail.dto.MailDeliveryRequestResponse;
import com.dc.dc.mail.dto.MailDeliveryStatusResponse;
import com.dc.dc.mail.service.MailVerificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth/email-verifications")
public class MailVerificationController {

    private static final Logger log = LoggerFactory.getLogger(MailVerificationController.class);
    private final MailVerificationService mailVerificationService;

    public MailVerificationController(MailVerificationService mailVerificationService) {
        this.mailVerificationService = mailVerificationService;
    }

    @PostMapping
    public ResponseEntity<MailDeliveryRequestResponse> sendVerificationCode(
            @RequestBody EmailVerificationRequest request
    ) {
        long startedAt = System.nanoTime();
        try {
            return ResponseEntity.accepted()
                    .body(mailVerificationService.sendVerificationCode(request.email()));
        } finally {
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
            log.info("이메일 인증번호 발송 API 전체 소요 시간: {}ms", elapsedMillis);
        }
    }

    @GetMapping("/status/{requestId}")
    public ResponseEntity<MailDeliveryStatusResponse> getDeliveryStatus(@PathVariable String requestId) {
        return ResponseEntity.ok(mailVerificationService.getDeliveryStatus(requestId));
    }

    @PostMapping("/confirm")
    public ResponseEntity<EmailVerificationResponse> confirmVerificationCode(
            @RequestBody EmailVerificationConfirmRequest request
    ) {
        return ResponseEntity.ok(
                mailVerificationService.confirmVerificationCode(request.email(), request.code(), request.requestId())
        );
    }
}
