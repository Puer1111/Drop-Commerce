package com.dc.dc.member.dto;

public record MemberDetailResponse(
        String displayName,
        String accountType,
        String loginId,
        String email,
        String postcode,
        String roadAddress,
        String detailAddress
) {
}
