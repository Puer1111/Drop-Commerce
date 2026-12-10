package com.dc.dc.member.dto;

public record SignupRequest(
        String loginId,
        String email,
        String password,
        String postcode,
        String roadAddress,
        String detailAddress
) {
}
