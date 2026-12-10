package com.dc.dc.kakao.service;

import com.dc.dc.member.dto.LoginResponse;
import com.dc.dc.common.security.JwtTokenService;
import com.dc.dc.auth.service.OAuthAccountService;
import tools.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class KakaoOAuthService {

    private static final String AUTHORIZATION_URL = "https://kauth.kakao.com/oauth/authorize";
    private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    private static final String USER_INFO_URL = "https://kapi.kakao.com/v2/user/me";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RestClient restClient = RestClient.create();
    private final JwtTokenService jwtTokenService;
    private final OAuthAccountService oauthAccountService;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;

    public KakaoOAuthService(
            JwtTokenService jwtTokenService,
            OAuthAccountService oauthAccountService,
            @Value("${kakao.client.id:}") String clientId,
            @Value("${kakao.client.secret:}") String clientSecret,
            @Value("${kakao.redirect.uri:http://localhost:8080/auth/kakao/callback}") String redirectUri
    ) {
        this.jwtTokenService = jwtTokenService;
        this.oauthAccountService = oauthAccountService;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
    }

    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank() && !redirectUri.isBlank();
    }

    public String createState() {
        byte[] stateBytes = new byte[32];
        SECURE_RANDOM.nextBytes(stateBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes);
    }

    public boolean isValidState(String expectedState, String receivedState) {
        return receivedState != null && MessageDigest.isEqual(
                expectedState.getBytes(StandardCharsets.UTF_8),
                receivedState.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String createAuthorizationUrl(String state) {
        return UriComponentsBuilder.fromUriString(AUTHORIZATION_URL)
                .queryParam("response_type", "code")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    public LoginResponse login(String authorizationCode) {
        String kakaoAccessToken = requestAccessToken(authorizationCode);
        JsonNode profile = requestUserProfile(kakaoAccessToken);
        String kakaoUserId = profile.path("id").asText();
        if (kakaoUserId.isBlank()) {
            throw new IllegalStateException("카카오 사용자 식별자를 확인할 수 없습니다.");
        }

        String nickname = profile.path("kakao_account").path("profile").path("nickname").asText(null);
        String email = profile.path("kakao_account").path("email").asText(null);
        var member = oauthAccountService.findOrCreateKakaoMember(kakaoUserId, nickname, email);
        return jwtTokenService.issue(
                "kakao:" + kakaoUserId,
                "ROLE_" + member.getRole().name(),
                member.getDisplayName()
        );
    }

    private String requestAccessToken(String authorizationCode) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        form.add("code", authorizationCode);

        JsonNode tokenResponse = restClient.post()
                .uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);

        String accessToken = tokenResponse == null ? "" : tokenResponse.path("access_token").asText();
        if (accessToken.isBlank()) {
            throw new IllegalStateException("카카오 액세스 토큰을 발급받지 못했습니다.");
        }
        return accessToken;
    }

    private JsonNode requestUserProfile(String accessToken) {
        JsonNode profile = restClient.get()
                .uri(USER_INFO_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(JsonNode.class);
        if (profile == null || profile.path("id").isMissingNode()) {
            throw new IllegalStateException("카카오 사용자 정보를 조회하지 못했습니다.");
        }
        return profile;
    }
}
