package com.dc.dc.member.dto;

public record MemberProfileUpdateRequest(
        String displayName,
        String postcode,
        String roadAddress,
        String detailAddress
) {
}
