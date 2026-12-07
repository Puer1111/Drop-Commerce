package com.dc.dc.mail.service;

import com.dc.dc.mail.dto.EmailVerificationResponse;
import com.dc.dc.mail.dto.MailDeliveryRequestResponse;
import com.dc.dc.mail.dto.MailDeliveryStatusResponse;
import com.dc.dc.mail.entity.MailDeliveryStatus;
import com.dc.dc.mail.entity.MailFailureReason;
import com.dc.dc.mail.store.EmailVerificationStore;
import com.dc.dc.mail.store.EmailVerificationStore.RequestState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class MailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(MailVerificationService.class);
    private static final int MAX_ATTEMPTS = EmailVerificationStore.MAX_ATTEMPTS;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern CODE_PATTERN = Pattern.compile("^[0-9]{6}$");

    private final EmailVerificationStore emailVerificationStore;
    private final MailDeliveryService mailDeliveryService;
    private final SecureRandom secureRandom = new SecureRandom();

    public MailVerificationService(
            EmailVerificationStore emailVerificationStore,
            MailDeliveryService mailDeliveryService
    ) {
        this.emailVerificationStore = emailVerificationStore;
        this.mailDeliveryService = mailDeliveryService;
    }

    public MailDeliveryRequestResponse sendVerificationCode(String emailInput) {
        String email = normalizeAndValidateEmail(emailInput);
        if (emailVerificationStore.isVerified(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 인증된 이메일입니다.");
        }
        String requestId = UUID.randomUUID().toString();
        if (!emailVerificationStore.reserveCooldown(email, requestId)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "인증번호는 1분 후 다시 요청할 수 있습니다.");
        }

        String code = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));

        try {
            emailVerificationStore.createRequest(requestId, email);
            emailVerificationStore.storeCode(email, requestId, code);
            emailVerificationStore.resetAttempts(email);
        } catch (RuntimeException exception) {
            emailVerificationStore.deleteCodeForRequest(email, requestId);
            emailVerificationStore.releaseCooldown(email, requestId);
            log.error("인증 메일 요청 상태 저장에 실패했습니다. requestId={}", requestId, exception);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "인증 요청을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요."
            );
        }

        try {
            mailDeliveryService.sendVerificationEmail(requestId, email, code);
            return new MailDeliveryRequestResponse(
                    requestId,
                    MailDeliveryStatus.PENDING,
                    "메일 발송 요청이 접수되었습니다."
            );
        } catch (TaskRejectedException exception) {
            emailVerificationStore.markFailed(requestId, MailFailureReason.EXECUTOR_REJECTED);
            return new MailDeliveryRequestResponse(
                    requestId,
                    MailDeliveryStatus.FAILED,
                    MailFailureReason.EXECUTOR_REJECTED.getUserMessage()
            );
        }
    }

    public MailDeliveryStatusResponse getDeliveryStatus(String requestId) {
        RequestState state = emailVerificationStore.findRequest(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "메일 발송 요청을 찾을 수 없습니다."));

        String message = state.status() == MailDeliveryStatus.FAILED && state.failureReason() != null
                ? state.failureReason().getUserMessage()
                : statusMessage(state.status());
        return new MailDeliveryStatusResponse(state.status(), message, state.failureReason());
    }

    public EmailVerificationResponse confirmVerificationCode(String emailInput, String codeInput, String requestId) {
        String email = normalizeAndValidateEmail(emailInput);
        if (requestId == null || requestId.isBlank()) {
            return new EmailVerificationResponse(false, "인증 요청 정보가 없습니다. 인증번호를 다시 요청해 주세요.");
        }

        RequestState state = emailVerificationStore.findRequest(requestId).orElse(null);
        if (state == null || !email.equals(state.email())) {
            return new EmailVerificationResponse(false, "인증 요청이 만료되었거나 유효하지 않습니다.");
        }
        if (state.status() == MailDeliveryStatus.PENDING) {
            return new EmailVerificationResponse(false, "메일 발송이 완료될 때까지 기다려 주세요.");
        }
        if (state.status() == MailDeliveryStatus.FAILED) {
            String reason = state.failureReason() == null
                    ? "메일 발송에 실패했습니다. 다시 요청해 주세요."
                    : state.failureReason().getUserMessage();
            return new EmailVerificationResponse(false, reason);
        }
        if (emailVerificationStore.isVerified(email)) {
            return new EmailVerificationResponse(true, "이미 인증된 이메일입니다.");
        }
        if (!emailVerificationStore.hasCodeForRequest(email, requestId)) {
            return new EmailVerificationResponse(false, "인증번호가 만료되었습니다. 다시 발송해 주세요.");
        }

        long attempts = emailVerificationStore.incrementAttempts(email);
        if (attempts > MAX_ATTEMPTS) {
            return new EmailVerificationResponse(false, "인증 시도 횟수를 초과했습니다. 인증번호를 다시 요청해 주세요.");
        }
        if (codeInput == null || !CODE_PATTERN.matcher(codeInput.trim()).matches()) {
            return new EmailVerificationResponse(false, "인증번호가 맞지 않습니다.");
        }
        if (!emailVerificationStore.isCodeValid(email, requestId, codeInput.trim())) {
            return new EmailVerificationResponse(false, "인증번호가 맞지 않습니다.");
        }

        emailVerificationStore.markVerified(email);
        return new EmailVerificationResponse(true, "일치합니다.");
    }

    private String normalizeAndValidateEmail(String emailInput) {
        if (emailInput == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "이메일을 입력해 주세요.");
        }
        String email = emailInput.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "올바른 이메일 주소를 입력해 주세요.");
        }
        return email;
    }

    private String statusMessage(MailDeliveryStatus status) {
        return switch (status) {
            case PENDING -> "메일을 발송하고 있습니다.";
            case SENT -> "인증번호를 이메일로 보냈습니다.";
            case FAILED -> "메일 발송에 실패했습니다.";
        };
    }
}
