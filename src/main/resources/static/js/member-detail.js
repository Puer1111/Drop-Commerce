const memberDetailNotice = document.querySelector("#member-detail-notice");
const memberDetailLoadNotice = document.querySelector("#member-detail-load-notice");
const memberDetailFields = document.querySelector("#member-detail-fields");
const displayNameInput = document.querySelector("#member-display-name");
const postcodeInput = document.querySelector("#member-postcode");
const roadAddressInput = document.querySelector("#member-road-address");
const detailAddressInput = document.querySelector("#member-detail-address");
const findAddressButton = document.querySelector("#member-find-address");
const saveButton = document.querySelector("#member-save-edit");

function setMemberField(id, value, emptyText = "등록되지 않음") {
    document.querySelector(id).value = value || emptyText;
}

function setAddressFields(profile) {
    postcodeInput.value = profile.postcode || "";
    roadAddressInput.value = profile.roadAddress || "";
    detailAddressInput.value = profile.detailAddress || "";
}

async function readResponse(response) {
    const contentType = response.headers.get("content-type") || "";
    if (!contentType.includes("json")) {
        return {};
    }
    return response.json();
}

function handleUnauthorized() {
    sessionStorage.removeItem("accessToken");
    window.location.replace("/login");
}

function renderProfile(profile) {
    displayNameInput.value = profile.displayName || "";
    setMemberField("#member-login-id", profile.loginId);
    setMemberField("#member-email", profile.email, "카카오에서 제공하지 않음");
    setAddressFields(profile);
    memberDetailFields.hidden = false;
}

async function loadMemberDetail() {
    const accessToken = sessionStorage.getItem("accessToken");
    if (!accessToken) {
        window.location.replace("/login");
        return;
    }

    try {
        const response = await fetch("/auth/members/profile", {
            headers: { Authorization: `Bearer ${accessToken}` }
        });
        if (response.status === 401) {
            handleUnauthorized();
            return;
        }

        const profile = await readResponse(response);
        if (!response.ok) {
            throw new Error(profile.detail || "회원 정보를 불러오지 못했습니다.");
        }

        renderProfile(profile);
        memberDetailLoadNotice.textContent = "";
    } catch (error) {
        memberDetailLoadNotice.textContent = error.message || "회원 정보를 불러오지 못했습니다.";
    }
}

findAddressButton.addEventListener("click", () => {
    if (!window.kakao || !window.kakao.Postcode) {
        memberDetailNotice.textContent = "주소 검색 서비스를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.";
        return;
    }

    new window.kakao.Postcode({
        oncomplete(data) {
            postcodeInput.value = data.zonecode;
            roadAddressInput.value = data.roadAddress;
            detailAddressInput.focus();
            memberDetailNotice.textContent = "";
        }
    }).open();
});

saveButton.addEventListener("click", async () => {
    const displayName = displayNameInput.value.trim();
    const postcode = postcodeInput.value.trim();
    const roadAddress = roadAddressInput.value.trim();
    const detailAddress = detailAddressInput.value.trim();

    if (!displayName || displayName.length > 50) {
        memberDetailNotice.textContent = "표시 이름은 1~50자로 입력해 주세요.";
        displayNameInput.focus();
        return;
    }
    if (!postcode || !roadAddress || !detailAddress) {
        memberDetailNotice.textContent = "우편번호, 도로명 주소, 상세 주소를 모두 입력해 주세요.";
        detailAddressInput.focus();
        return;
    }

    const accessToken = sessionStorage.getItem("accessToken");
    if (!accessToken) {
        handleUnauthorized();
        return;
    }

    saveButton.disabled = true;
    memberDetailNotice.textContent = "주소를 저장하고 있습니다.";
    memberDetailNotice.classList.remove("is-success");

    try {
        const response = await fetch("/auth/members/profile", {
            method: "PUT",
            headers: {
                Authorization: `Bearer ${accessToken}`,
                "Content-Type": "application/json"
            },
            body: JSON.stringify({ displayName, postcode, roadAddress, detailAddress })
        });
        if (response.status === 401) {
            handleUnauthorized();
            return;
        }

        const result = await readResponse(response);
        if (!response.ok) {
            throw new Error(result.detail || "정보를 저장하지 못했습니다.");
        }
        if (!result.accessToken) {
            throw new Error("정보는 저장했지만 새 로그인 정보를 받지 못했습니다. 다시 로그인해 주세요.");
        }

        sessionStorage.setItem("accessToken", result.accessToken);
        window.location.assign("/index.html");
    } catch (error) {
        memberDetailNotice.textContent = error.message || "정보를 저장하지 못했습니다.";
    } finally {
        saveButton.disabled = false;
    }
});

loadMemberDetail();
