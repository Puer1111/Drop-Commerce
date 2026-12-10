const loginForm = document.querySelector("#login-form");
const loginNotice = document.querySelector("#login-notice");

async function completeKakaoLogin() {
    const signupResult = new URLSearchParams(window.location.search).get("signup");
    if (signupResult === "success") {
        window.history.replaceState({}, document.title, window.location.pathname);
        loginNotice.textContent = "회원가입이 완료되었습니다. 로그인해 주세요.";
        loginNotice.classList.add("is-success");
    }

    const oauthResult = new URLSearchParams(window.location.search).get("oauth");
    if (!oauthResult) {
        return;
    }

    window.history.replaceState({}, document.title, window.location.pathname);
    if (oauthResult === "unconfigured") {
        loginNotice.textContent = "카카오 로그인 설정이 완료되지 않았습니다.";
        return;
    }
    if (oauthResult !== "success") {
        loginNotice.textContent = "카카오 로그인에 실패했습니다. 다시 시도해 주세요.";
        return;
    }

    try {
        const response = await fetch("/auth/kakao/token");
        if (!response.ok) {
            throw new Error("카카오 로그인 결과를 확인하지 못했습니다.");
        }
        const result = await response.json();
        sessionStorage.setItem("accessToken", result.accessToken);
        window.refreshHeaderAuth?.();
        window.location.replace("/");
    } catch (error) {
        loginNotice.textContent = error.message || "카카오 로그인에 실패했습니다.";
    }
}

completeKakaoLogin();

loginForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    loginNotice.textContent = "";
    loginNotice.classList.remove("is-success");

    const loginId = document.querySelector("#loginId").value.trim();
    const password = document.querySelector("#password").value;

    try {
        const response = await fetch("/auth/members/login", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ loginId, password })
        });
        const result = await response.json();

        if (!response.ok) {
            throw new Error(result.detail || result.message || "아이디 또는 비밀번호를 확인해 주세요.");
        }

        sessionStorage.setItem("accessToken", result.accessToken);
        window.refreshHeaderAuth?.();
        window.location.replace("/");
    } catch (error) {
        loginNotice.textContent = error.message || "로그인 중 오류가 발생했습니다.";
    }
});
