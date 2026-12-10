package com.dc.dc.kakao.controller;

import com.dc.dc.kakao.service.KakaoOAuthService;
import com.dc.dc.member.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Controller
@RequestMapping("/auth/kakao")
public class KakaoAuthController {

    private static final String OAUTH_STATE_SESSION_KEY = "KAKAO_OAUTH_STATE";
    private static final String LOGIN_RESPONSE_SESSION_KEY = "KAKAO_LOGIN_RESPONSE";

    private final KakaoOAuthService kakaoOAuthService;

    public KakaoAuthController(KakaoOAuthService kakaoOAuthService) {
        this.kakaoOAuthService = kakaoOAuthService;
    }

    @GetMapping("/login")
    public ResponseEntity<Void> login(HttpServletRequest request) {
        if (!kakaoOAuthService.isConfigured()) {
            return redirect("/login?oauth=unconfigured");
        }

        String state = kakaoOAuthService.createState();
        request.getSession(true).setAttribute(OAUTH_STATE_SESSION_KEY, state);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(kakaoOAuthService.createAuthorizationUrl(state)))
                .build();
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return redirect("/login?oauth=failed");
        }

        Object savedState = session.getAttribute(OAUTH_STATE_SESSION_KEY);
        session.removeAttribute(OAUTH_STATE_SESSION_KEY);
        if (error != null || code == null || !(savedState instanceof String expectedState)
                || !kakaoOAuthService.isValidState(expectedState, state)) {
            return redirect("/login?oauth=failed");
        }

        try {
            LoginResponse loginResponse = kakaoOAuthService.login(code);
            session.setAttribute(LOGIN_RESPONSE_SESSION_KEY, loginResponse);
            return redirect("/login?oauth=success");
        } catch (RuntimeException exception) {
            return redirect("/login?oauth=failed");
        }
    }

    @GetMapping("/token")
    public ResponseEntity<LoginResponse> consumeLoginResponse(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "완료된 카카오 로그인이 없습니다.");
        }

        Object loginResponse = session.getAttribute(LOGIN_RESPONSE_SESSION_KEY);
        session.removeAttribute(LOGIN_RESPONSE_SESSION_KEY);
        if (!(loginResponse instanceof LoginResponse response)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "완료된 카카오 로그인이 없습니다.");
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    private ResponseEntity<Void> redirect(String path) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(path)).build();
    }
}
