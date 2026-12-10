package com.dc.dc.common.validation;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class MemberAddressValidator {

    private MemberAddressValidator() {
    }

    public static Address validateAndNormalize(String postcodeInput, String roadAddressInput, String detailAddressInput) {
        String postcode = postcodeInput == null ? "" : postcodeInput.trim();
        String roadAddress = roadAddressInput == null ? "" : roadAddressInput.trim();
        String detailAddress = detailAddressInput == null ? "" : detailAddressInput.trim();

        if (postcode.isBlank() || postcode.length() > 10
                || roadAddress.isBlank() || roadAddress.length() > 300
                || detailAddress.isBlank() || detailAddress.length() > 300) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "주소 정보를 확인해 주세요.");
        }

        return new Address(postcode, roadAddress, detailAddress);
    }

    public record Address(String postcode, String roadAddress, String detailAddress) {
    }
}
