package com.dc.dc.mail.store;

import com.dc.dc.mail.entity.MailDeliveryStatus;
import com.dc.dc.mail.entity.MailFailureReason;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class EmailVerificationStore {

    public static final Duration REQUEST_TTL = Duration.ofMinutes(10);
    public static final Duration CODE_TTL = Duration.ofMinutes(5);
    public static final Duration COOLDOWN_TTL = Duration.ofSeconds(60);
    public static final Duration ATTEMPTS_TTL = Duration.ofMinutes(5);
    public static final Duration VERIFIED_TTL = Duration.ofMinutes(30);
    public static final int MAX_ATTEMPTS = 5;

    private static final DefaultRedisScript<Long> INCREMENT_ATTEMPTS_SCRIPT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); " +
                    "if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; " +
                    "return count;",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    public EmailVerificationStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean reserveCooldown(String email, String requestId) {
        Boolean reserved = redisTemplate.opsForValue().setIfAbsent(
                cooldownKey(email),
                requestId,
                COOLDOWN_TTL
        );
        return Boolean.TRUE.equals(reserved);
    }

    public void releaseCooldown(String email, String requestId) {
        String key = cooldownKey(email);
        if (requestId.equals(redisTemplate.opsForValue().get(key))) {
            redisTemplate.delete(key);
        }
    }

    public void createRequest(String requestId, String email) {
        Map<String, String> fields = new HashMap<>();
        fields.put("email", email);
        fields.put("status", MailDeliveryStatus.PENDING.name());
        fields.put("failureReason", "");

        String key = requestKey(requestId);
        redisTemplate.opsForHash().putAll(key, fields);
        redisTemplate.expire(key, REQUEST_TTL);
    }

    public void storeCode(String email, String requestId, String code) {
        redisTemplate.opsForValue().set(
                codeKey(email),
                requestId + ":" + code,
                CODE_TTL
        );
    }

    public boolean hasCode(String email) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(codeKey(email)));
    }

    public boolean hasCodeForRequest(String email, String requestId) {
        String storedValue = redisTemplate.opsForValue().get(codeKey(email));
        return storedValue != null && storedValue.startsWith(requestId + ":");
    }

    public void deleteCode(String email) {
        redisTemplate.delete(codeKey(email));
    }

    public void resetAttempts(String email) {
        redisTemplate.delete(attemptsKey(email));
    }

    public long incrementAttempts(String email) {
        Long count = redisTemplate.execute(
                INCREMENT_ATTEMPTS_SCRIPT,
                List.of(attemptsKey(email)),
                Long.toString(ATTEMPTS_TTL.toSeconds())
        );
        return count == null ? MAX_ATTEMPTS + 1L : count;
    }

    public boolean isVerified(String email) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(verifiedKey(email)));
    }

    public void markVerified(String email) {
        redisTemplate.opsForValue().set(verifiedKey(email), "1", VERIFIED_TTL);
        deleteCode(email);
        resetAttempts(email);
    }

    public boolean isCodeValid(String email, String requestId, String submittedCode) {
        String storedValue = redisTemplate.opsForValue().get(codeKey(email));
        if (storedValue == null) {
            return false;
        }

        int separatorIndex = storedValue.indexOf(':');
        if (separatorIndex < 0 || !requestId.equals(storedValue.substring(0, separatorIndex))) {
            return false;
        }

        byte[] expected = storedValue.substring(separatorIndex + 1).getBytes(StandardCharsets.UTF_8);
        byte[] actual = submittedCode.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    public Optional<RequestState> findRequest(String requestId) {
        Map<Object, Object> values = redisTemplate.opsForHash().entries(requestKey(requestId));
        if (values.isEmpty()) {
            return Optional.empty();
        }

        String email = (String) values.get("email");
        String statusValue = (String) values.get("status");
        String failureReasonValue = (String) values.get("failureReason");
        if (email == null || statusValue == null) {
            return Optional.empty();
        }

        MailDeliveryStatus status = MailDeliveryStatus.valueOf(statusValue);
        MailFailureReason failureReason = failureReasonValue == null || failureReasonValue.isBlank()
                ? null
                : MailFailureReason.valueOf(failureReasonValue);
        return Optional.of(new RequestState(email, status, failureReason));
    }

    public void markSent(String requestId) {
        updateRequestStatus(requestId, MailDeliveryStatus.SENT, "");
    }

    public void markFailed(String requestId, MailFailureReason failureReason) {
        Optional<RequestState> state = findRequest(requestId);
        updateRequestStatus(requestId, MailDeliveryStatus.FAILED, failureReason.name());
        state.ifPresent(request -> {
            deleteCodeForRequest(request.email(), requestId);
            releaseCooldown(request.email(), requestId);
        });
    }

    public void deleteCodeForRequest(String email, String requestId) {
        String key = codeKey(email);
        String currentValue = redisTemplate.opsForValue().get(key);
        if (currentValue != null && currentValue.startsWith(requestId + ":")) {
            redisTemplate.delete(key);
        }
    }

    private void updateRequestStatus(String requestId, MailDeliveryStatus status, String failureReason) {
        String key = requestKey(requestId);
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
            return;
        }
        redisTemplate.opsForHash().put(key, "status", status.name());
        redisTemplate.opsForHash().put(key, "failureReason", failureReason);
    }

    static String requestKey(String requestId) {
        return "email:req:" + requestId;
    }

    static String codeKey(String email) {
        return "email:code:" + email;
    }

    static String cooldownKey(String email) {
        return "email:cooldown:" + email;
    }

    static String attemptsKey(String email) {
        return "email:attempts:" + email;
    }

    static String verifiedKey(String email) {
        return "email:verified:" + email;
    }

    public record RequestState(String email, MailDeliveryStatus status, MailFailureReason failureReason) {
    }
}
