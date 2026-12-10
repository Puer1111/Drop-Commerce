package com.dc.dc.member.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
