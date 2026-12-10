package com.dc.dc.common.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class JwtTokenRevocationService {

    private static final String REVOKED_TOKEN_KEY_PREFIX = "auth:jwt:revoked:";
    private static final String REVOKED_VALUE = "revoked";

    private final StringRedisTemplate redisTemplate;
    private final JwtDecoder jwtDecoder;

    public JwtTokenRevocationService(StringRedisTemplate redisTemplate, JwtDecoder jwtDecoder) {
        this.redisTemplate = redisTemplate;
        this.jwtDecoder = jwtDecoder;
    }

    public boolean isRevoked(String tokenId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key(tokenId)));
    }

    public void revoke(String tokenValue) {
        Jwt jwt = jwtDecoder.decode(tokenValue);
        String tokenId = jwt.getId();
        Instant expiresAt = jwt.getExpiresAt();
        if (tokenId == null || tokenId.isBlank() || expiresAt == null) {
            throw new IllegalArgumentException("JWT 폐기에 필요한 정보가 없습니다.");
        }

        Duration remainingLifetime = Duration.between(Instant.now(), expiresAt);
        if (!remainingLifetime.isPositive()) {
            return;
        }

        redisTemplate.opsForValue().set(key(tokenId), REVOKED_VALUE, remainingLifetime);
    }

    private String key(String tokenId) {
        return REVOKED_TOKEN_KEY_PREFIX + tokenId;
    }
}
