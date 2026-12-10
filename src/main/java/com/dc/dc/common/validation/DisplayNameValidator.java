package com.dc.dc.common.validation;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class DisplayNameValidator {

    private DisplayNameValidator() {
    }

    public static String validateAndNormalize(String displayNameInput) {
        String displayName = displayNameInput == null ? "" : displayNameInput.trim();
        if (displayName.isBlank() || displayName.length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "표시 이름은 1~50자로 입력해 주세요.");
        }
        return displayName;
    }
}
