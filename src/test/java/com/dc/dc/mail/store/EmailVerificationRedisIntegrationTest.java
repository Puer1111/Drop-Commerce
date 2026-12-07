package com.dc.dc.mail.store;

import com.dc.dc.mail.dto.EmailVerificationResponse;
import com.dc.dc.mail.entity.MailDeliveryStatus;
import com.dc.dc.mail.entity.MailFailureReason;
import com.dc.dc.mail.service.MailDeliveryService;
import com.dc.dc.mail.service.MailVerificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

@Testcontainers
class EmailVerificationRedisIntegrationTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>(
            DockerImageName.parse("redis:7.4-alpine")
    ).withExposedPorts(6379);

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redisTemplate;
    private EmailVerificationStore store;
    private JavaMailSender mailSender;
    private MailDeliveryService mailDeliveryService;
    private MailVerificationService mailVerificationService;

    @BeforeEach
    void setUp() {
        connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        try (RedisConnection connection = redisTemplate.getConnectionFactory().getConnection()) {
            connection.serverCommands().flushDb();
        }

        store = new EmailVerificationStore(redisTemplate);
        mailSender = mock(JavaMailSender.class);
        mailDeliveryService = new MailDeliveryService(mailSender, store, "drop@example.com");
        mailVerificationService = new MailVerificationService(store, mailDeliveryService);
    }

    @AfterEach
    void tearDown() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void 발송실패시_FAILED상태와쿨다운해제를저장한다() {
        String email = "mail-failure@example.com";
        String requestId = UUID.randomUUID().toString();
        assertTrue(store.reserveCooldown(email, requestId));
        store.createRequest(requestId, email);
        store.storeCode(email, requestId, "123456");
        doThrow(new MailSendException("원본 SMTP 예외 메시지"))
                .when(mailSender)
                .send(any(SimpleMailMessage.class));

        mailDeliveryService.sendVerificationEmail(requestId, email, "123456");

        EmailVerificationStore.RequestState state = store.findRequest(requestId).orElseThrow();
        assertEquals(MailDeliveryStatus.FAILED, state.status());
        assertEquals(MailFailureReason.SMTP_SEND_FAILED, state.failureReason());
        assertFalse(store.hasCode(email));
        assertTrue(store.reserveCooldown(email, requestId));
        assertFalse(mailVerificationService.getDeliveryStatus(requestId).message().contains("원본 SMTP 예외 메시지"));
    }

    @Test
    void PENDING상태에서는인증을거부한다() {
        String email = "mail-pending@example.com";
        String requestId = UUID.randomUUID().toString();
        store.reserveCooldown(email, requestId);
        store.createRequest(requestId, email);
        store.storeCode(email, requestId, "123456");

        EmailVerificationResponse response = mailVerificationService.confirmVerificationCode(
                email,
                "123456",
                requestId
        );

        assertFalse(response.verified());
        assertTrue(response.message().contains("발송이 완료"));
        assertNull(redisTemplate.opsForValue().get("email:attempts:" + email));
    }

    @Test
    void 여섯번째인증시도부터거부한다() {
        String email = "mail-attempts@example.com";
        String requestId = UUID.randomUUID().toString();
        store.reserveCooldown(email, requestId);
        store.createRequest(requestId, email);
        store.storeCode(email, requestId, "123456");
        store.markSent(requestId);

        for (int attempt = 1; attempt <= 5; attempt++) {
            EmailVerificationResponse response = mailVerificationService.confirmVerificationCode(
                    email,
                    "999999",
                    requestId
            );
            assertFalse(response.verified());
            assertEquals("인증번호가 맞지 않습니다.", response.message());
        }

        EmailVerificationResponse sixthAttempt = mailVerificationService.confirmVerificationCode(
                email,
                "999999",
                requestId
        );
        assertFalse(sixthAttempt.verified());
        assertTrue(sixthAttempt.message().contains("횟수를 초과"));
    }

    @Test
    void 요청상태키TTL만료후상태조회는404를반환한다() throws InterruptedException {
        String requestId = UUID.randomUUID().toString();
        store.createRequest(requestId, "mail-ttl@example.com");
        redisTemplate.expire("email:req:" + requestId, Duration.ofMillis(100));
        Thread.sleep(200);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> mailVerificationService.getDeliveryStatus(requestId)
        );
        assertEquals(404, exception.getStatusCode().value());
    }
}
