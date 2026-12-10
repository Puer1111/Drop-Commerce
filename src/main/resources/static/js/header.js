(() => {
    const memberMenuLink = document.querySelector("#member-menu-link");
    const logoutButton = document.querySelector("#logout-button");
    if (!memberMenuLink) {
        return;
    }

    let expirationTimer;

    function decodePayload(token) {
        const payloadPart = token.split(".")[1];
        if (!payloadPart) {
            return null;
        }

        const base64 = payloadPart.replace(/-/g, "+").replace(/_/g, "/");
        const paddedBase64 = base64.padEnd(Math.ceil(base64.length / 4) * 4, "=");
        const binary = atob(paddedBase64);
        const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
        return JSON.parse(new TextDecoder().decode(bytes));
    }

    function showSignedOut() {
        memberMenuLink.textContent = "회원가입";
        memberMenuLink.href = "/signup";
        memberMenuLink.removeAttribute("aria-label");
        logoutButton.hidden = true;
    }

    function refreshHeaderAuth() {
        window.clearTimeout(expirationTimer);
        const token = sessionStorage.getItem("accessToken");
        if (!token) {
            showSignedOut();
            return;
        }

        try {
            const payload = decodePayload(token);
            const expiresAt = Number(payload?.exp) * 1000;
            if (!payload || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
                sessionStorage.removeItem("accessToken");
                showSignedOut();
                return;
            }

            const displayName = payload.name || payload.sub || "회원";
            memberMenuLink.textContent = `${displayName}님`;
            memberMenuLink.href = "/auth/members/detail";
            memberMenuLink.setAttribute("aria-label", `${displayName}님 로그인 상태`);
            logoutButton.hidden = false;
            expirationTimer = window.setTimeout(refreshHeaderAuth, expiresAt - Date.now() + 100);
        } catch (error) {
            sessionStorage.removeItem("accessToken");
            showSignedOut();
        }
    }

    window.refreshHeaderAuth = refreshHeaderAuth;
    refreshHeaderAuth();

    logoutButton.addEventListener("click", async () => {
        logoutButton.disabled = true;
        const token = sessionStorage.getItem("accessToken");
        let revocationSucceeded = false;

        try {
            const response = await fetch("/auth/members/logout", {
                method: "POST",
                headers: { Authorization: `Bearer ${token}` }
            });
            revocationSucceeded = response.ok;
        } catch {
            revocationSucceeded = false;
        }

        sessionStorage.removeItem("accessToken");
        if (!revocationSucceeded) {
            window.alert("브라우저에서는 로그아웃했지만 서버에서 토큰 폐기를 확인하지 못했습니다.");
        }
        window.location.replace("/");
    });
})();
