const addressButton = document.querySelector("#find-address");
const signupForm = document.querySelector("#signup-form");
const formNotice = document.querySelector("#form-notice");
const emailInput = document.querySelector("#email");
const verificationCodeInput = document.querySelector("#verificationCode");
const verificationResult = document.querySelector("#verification-result");
const loginIdInput = document.querySelector("#loginId");
const passwordInput = document.querySelector("#password");
const passwordConfirmInput = document.querySelector("#passwordConfirm");
const loginIdFeedback = document.querySelector("#login-id-feedback");
const passwordFeedback = document.querySelector("#password-feedback");
const passwordConfirmFeedback = document.querySelector("#password-confirm-feedback");
let verifiedEmail = null;
let availableLoginId = null;
let activeMailRequestId = null;

function showFieldResult(element, message, isSuccess, isPending = false) {
    element.textContent = message;
    element.classList.toggle("is-visible", message.length > 0);
    element.classList.toggle("is-success", isSuccess);
    element.classList.toggle("is-error", !isSuccess && message.length > 0);
    element.classList.toggle("is-pending", isPending);
}

function showVerificationResult(message, isSuccess, isPending = false) {
    showFieldResult(verificationResult, message, isSuccess, isPending);
}

function wait(milliseconds) {
    return new Promise((resolve) => window.setTimeout(resolve, milliseconds));
}

async function monitorMailDelivery(requestId, requestedEmail) {
    const maxChecks = 30;

    for (let check = 0; check < maxChecks; check++) {
        if (emailInput.value.trim() !== requestedEmail) {
            return;
        }

        try {
            const response = await fetch(`/auth/email-verifications/status/${encodeURIComponent(requestId)}`);
            const result = await readJsonResponse(response);

            if (!response.ok) {
                showVerificationResult(result.message || result.detail || "발송 상태를 확인하지 못했습니다.", false);
                return;
            }

            if (result.status === "SENT") {
                showVerificationResult(result.message || "인증번호를 이메일로 보냈습니다.", true);
                window.alert("전송되었습니다");
                return;
            }

            if (result.status === "FAILED") {
                activeMailRequestId = null;
                showVerificationResult(result.message || result.failureReason || "메일 발송에 실패했습니다.", false);
                return;
            }

            showVerificationResult("인증번호를 보내고 있습니다.", false, true);
        } catch (error) {
            showVerificationResult(error.message || "발송 상태를 확인하지 못했습니다.", false);
            return;
        }

        await wait(500);
    }

    showVerificationResult("메일 발송이 진행 중입니다. 잠시 후 다시 확인해 주세요.", false, true);
}

function validatePassword() {
    const value = passwordInput.value;
    const hasSpecialCharacter = /[\p{P}\p{S}]/u.test(value);
    const isValid = value.length >= 8 && hasSpecialCharacter;

    passwordInput.setCustomValidity(value.length === 0 || isValid
        ? ""
        : "비밀번호는 특수문자를 포함해 8자 이상이어야 합니다.");

    if (value.length === 0) {
        showFieldResult(passwordFeedback, "", false);
    } else if (isValid) {
        showFieldResult(passwordFeedback, "사용 가능한 비밀번호입니다.", true);
    } else {
        showFieldResult(passwordFeedback, "특수문자를 포함해 8자 이상 입력해 주세요.", false);
    }

    validatePasswordConfirmation();
}

function validatePasswordConfirmation() {
    const confirmation = passwordConfirmInput.value;
    const matches = confirmation.length > 0 && confirmation === passwordInput.value;

    passwordConfirmInput.setCustomValidity(confirmation.length === 0 || matches
        ? ""
        : "비밀번호가 일치하지 않습니다.");

    if (confirmation.length === 0) {
        showFieldResult(passwordConfirmFeedback, "", false);
    } else if (matches) {
        showFieldResult(passwordConfirmFeedback, "일치합니다.", true);
    } else {
        showFieldResult(passwordConfirmFeedback, "일치하지 않습니다.", false);
    }
}

emailInput.addEventListener("input", () => {
    verifiedEmail = null;
    activeMailRequestId = null;
    showVerificationResult("", false);
});

verificationCodeInput.addEventListener("input", () => {
    verifiedEmail = null;
    showVerificationResult("", false);
});

loginIdInput.addEventListener("input", () => {
    availableLoginId = null;
    showFieldResult(loginIdFeedback, "", false);
});

passwordInput.addEventListener("input", validatePassword);
passwordConfirmInput.addEventListener("input", validatePasswordConfirmation);

document.querySelectorAll("[data-password-toggle]").forEach((button) => {
    button.addEventListener("click", () => {
        const input = document.querySelector(button.dataset.passwordToggle);
        const isVisible = input.type === "text";

        input.type = isVisible ? "password" : "text";
        button.setAttribute("aria-pressed", String(!isVisible));
        button.setAttribute(
            "aria-label",
            isVisible ? "비밀번호 표시" : "비밀번호 숨기기"
        );
    });
});

document.querySelector("#check-login-id").addEventListener("click", async () => {
    loginIdInput.setCustomValidity("");
    if (!loginIdInput.reportValidity()) {
        return;
    }

    try {
        const query = new URLSearchParams({ loginId: loginIdInput.value.trim() });
        const response = await fetch(`/auth/members/id-availability?${query.toString()}`);
        const result = await readJsonResponse(response);

        if (response.ok && result.available === true) {
            availableLoginId = loginIdInput.value.trim();
            showFieldResult(loginIdFeedback, "사용 가능합니다.", true);
        } else if (result.available === false) {
            availableLoginId = null;
            showFieldResult(loginIdFeedback, result.message || "중복된 아이디입니다.", false);
        } else {
            availableLoginId = null;
            showFieldResult(loginIdFeedback, result.message || result.detail || "아이디 확인에 실패했습니다.", false);
        }
    } catch (error) {
        availableLoginId = null;
        showFieldResult(loginIdFeedback, error.message || "아이디 확인에 실패했습니다.", false);
    }
});

async function readJsonResponse(response) {
    const contentType = response.headers.get("content-type") || "";
    if (!contentType.includes("application/json")) {
        throw new Error("인증 API 응답을 확인할 수 없습니다.");
    }
    return response.json();
}

document.querySelector("#send-verification").addEventListener("click", async () => {
    emailInput.setCustomValidity("");
    if (!emailInput.reportValidity()) {
        return;
    }

    try {
        const response = await fetch("/auth/email-verifications", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ email: emailInput.value.trim() })
        });
        const result = await readJsonResponse(response);

        if (!response.ok) {
            showVerificationResult(result.message || result.detail || "인증번호 발송에 실패했습니다.", false);
            return;
        }

        if (result.status === "FAILED") {
            activeMailRequestId = null;
            showVerificationResult(result.message || "메일 발송에 실패했습니다.", false);
            return;
        }

        if (!result.requestId) {
            showVerificationResult("메일 발송 요청 정보를 받지 못했습니다.", false);
            return;
        }

        activeMailRequestId = result.requestId;
        showVerificationResult("인증번호를 보내고 있습니다.", false, true);
        await monitorMailDelivery(result.requestId, emailInput.value.trim());
    } catch (error) {
        showVerificationResult(error.message || "인증번호 발송에 실패했습니다.", false);
    }
});

document.querySelector("#verify-email").addEventListener("click", async () => {
    const email = emailInput.value.trim();
    const code = verificationCodeInput.value.trim();

    if (!emailInput.reportValidity() || !verificationCodeInput.reportValidity()) {
        return;
    }
    if (!activeMailRequestId) {
        showVerificationResult("먼저 인증번호를 요청하고 발송 완료를 확인해 주세요.", false);
        return;
    }

    try {
        const response = await fetch("/auth/email-verifications/confirm", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ email, code, requestId: activeMailRequestId })
        });
        const result = await readJsonResponse(response);

        if (response.ok && result.verified === true) {
            verifiedEmail = email;
            showVerificationResult("일치합니다.", true);
        } else if (result.verified === false) {
            verifiedEmail = null;
            showVerificationResult(result.message || "인증번호가 맞지 않습니다.", false);
        } else {
            verifiedEmail = null;
            showVerificationResult(result.message || "인증번호 확인에 실패했습니다.", false);
        }
    } catch (error) {
        verifiedEmail = null;
        showVerificationResult(error.message || "인증번호 확인에 실패했습니다.", false);
    }
});

addressButton.addEventListener("click", () => {
    if (!window.kakao || !window.kakao.Postcode) {
        formNotice.textContent = "주소 검색 서비스를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.";
        return;
    }

    new window.kakao.Postcode({
        oncomplete(data) {
            document.querySelector("#postcode").value = data.zonecode;
            document.querySelector("#roadAddress").value = data.roadAddress;
            document.querySelector("#detailAddress").focus();
            formNotice.textContent = "";
        }
    }).open();
});

signupForm.addEventListener("submit", (event) => {
    event.preventDefault();
    if (availableLoginId !== loginIdInput.value.trim()) {
        showFieldResult(loginIdFeedback, "아이디 중복확인을 완료해 주세요.", false);
        return;
    }
    if (!passwordInput.reportValidity() || !passwordConfirmInput.reportValidity()) {
        return;
    }
    if (verifiedEmail !== emailInput.value.trim()) {
        showVerificationResult("회원가입 전에 이메일 인증을 완료해 주세요.", false);
        return;
    }

    const signupRequest = {
        loginId: loginIdInput.value.trim(),
        email: emailInput.value.trim(),
        password: passwordInput.value,
        postcode: document.querySelector("#postcode").value.trim(),
        roadAddress: document.querySelector("#roadAddress").value.trim(),
        detailAddress: document.querySelector("#detailAddress").value.trim()
    };

    fetch("/auth/members/signup", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(signupRequest)
    }).then(async (response) => {
        const result = await readJsonResponse(response);
        if (!response.ok) {
            throw new Error(result.detail || result.message || "회원가입에 실패했습니다.");
        }
        window.location.assign("/login?signup=success");
    }).catch((error) => {
        formNotice.textContent = error.message || "회원가입에 실패했습니다. 입력 정보를 확인해 주세요.";
    });
});
