package com.dc.dc.mail.service;

import com.dc.dc.mail.entity.MailFailureReason;
import com.dc.dc.mail.store.EmailVerificationStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class MailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(MailDeliveryService.class);

    private final JavaMailSender javaMailSender;
    private final EmailVerificationStore emailVerificationStore;
    private final String senderAddress;

    public MailDeliveryService(
            JavaMailSender javaMailSender,
            EmailVerificationStore emailVerificationStore,
            @Value("${spring.mail.username:}") String senderAddress
    ) {
        this.javaMailSender = javaMailSender;
        this.emailVerificationStore = emailVerificationStore;
        this.senderAddress = senderAddress;
    }

    @Async("mailTaskExecutor")
    public void sendVerificationEmail(String requestId, String email, String code) {
        long startedAt = System.nanoTime();
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            if (senderAddress != null && !senderAddress.isBlank()) {
                message.setFrom(senderAddress);
            }
            message.setTo(email);
            message.setSubject("DROP 이메일 인증번호");
            message.setText("DROP 회원가입 이메일 인증번호는 " + code + "입니다.\n인증번호는 5분간 유효합니다.");
            javaMailSender.send(message);
            emailVerificationStore.markSent(requestId);
            log.info("이메일 발송 완료, requestId={}", requestId);
        } catch (MailAuthenticationException exception) {
            recordFailure(requestId, MailFailureReason.SMTP_AUTHENTICATION_FAILED, exception);
        } catch (MailException exception) {
            recordFailure(requestId, MailFailureReason.SMTP_SEND_FAILED, exception);
        } catch (RuntimeException exception) {
            recordFailure(requestId, MailFailureReason.UNEXPECTED_FAILURE, exception);
        } finally {
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
            log.info("비동기 이메일 SMTP 발송 소요 시간: {}ms, requestId={}", elapsedMillis, requestId);
        }
    }

    private void recordFailure(String requestId, MailFailureReason reason, RuntimeException exception) {
        emailVerificationStore.markFailed(requestId, reason);
        log.error("이메일 발송 실패, requestId={}, failureReason={}", requestId, reason, exception);
    }
}
