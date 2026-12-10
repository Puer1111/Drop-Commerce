package com.dc.dc.member.controller;

import com.dc.dc.member.dto.IdAvailabilityResponse;
import com.dc.dc.member.dto.LoginRequest;
import com.dc.dc.member.dto.LoginResponse;
import com.dc.dc.member.dto.MemberDetailResponse;
import com.dc.dc.member.dto.MemberProfileUpdateRequest;
import com.dc.dc.member.dto.SignupRequest;
import com.dc.dc.member.dto.SignupResponse;
import com.dc.dc.member.service.MemberService;
import com.dc.dc.common.security.JwtTokenRevocationService;
import com.dc.dc.common.security.JwtTokenService;
import com.dc.dc.auth.service.OAuthAccountService;
import com.dc.dc.member.entity.Member;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/auth/members")
public class MemberController {

    private final MemberService memberService;
    private final JwtTokenRevocationService jwtTokenRevocationService;
    private final OAuthAccountService oauthAccountService;
    private final JwtTokenService jwtTokenService;

    public MemberController(
            MemberService memberService,
            JwtTokenRevocationService jwtTokenRevocationService,
            OAuthAccountService oauthAccountService,
            JwtTokenService jwtTokenService
    ) {
        this.memberService = memberService;
        this.jwtTokenRevocationService = jwtTokenRevocationService;
        this.oauthAccountService = oauthAccountService;
        this.jwtTokenService = jwtTokenService;
    }

    @GetMapping("/id-availability")
    @ResponseBody
    public IdAvailabilityResponse checkLoginIdAvailability(@RequestParam String loginId) {
        return memberService.checkLoginIdAvailability(loginId);
    }

    @PostMapping("/login")
    @ResponseBody
    public LoginResponse login(@RequestBody LoginRequest request) {
        return memberService.login(request);
    }

    @PostMapping("/signup")
    @ResponseBody
    public SignupResponse signup(@RequestBody SignupRequest request) {
        return memberService.signup(request);
    }

    @GetMapping("/detail")
    public String detailPage() {
        return "member-detail";
    }

    @GetMapping("/profile")
    @ResponseBody
    public MemberDetailResponse profile(Authentication authentication) {
        String subject = authentication.getName();
        if (subject.startsWith("kakao:")) {
            Member member = oauthAccountService.findKakaoMember(subject.substring("kakao:".length()));
            return memberService.getMemberDetailById(member.getId(), "카카오 계정", "카카오 로그인");
        }
        return memberService.getMemberDetailByLoginId(subject);
    }

    @PutMapping("/profile")
    @ResponseBody
    public LoginResponse updateProfile(
            @RequestBody MemberProfileUpdateRequest request,
            Authentication authentication
    ) {
        String subject = authentication.getName();
        if (subject.startsWith("kakao:")) {
            Member member = oauthAccountService.findKakaoMember(subject.substring("kakao:".length()));
            member = memberService.updateProfileById(
                    member.getId(),
                    request.displayName(),
                    request.postcode(),
                    request.roadAddress(),
                    request.detailAddress()
            );
            return jwtTokenService.issue(subject, "ROLE_" + member.getRole().name(), member.getDisplayName());
        }

        Member member = memberService.updateProfileByLoginId(
                    subject,
                    request.displayName(),
                    request.postcode(),
                    request.roadAddress(),
                    request.detailAddress()
        );
        return jwtTokenService.issue(subject, "ROLE_" + member.getRole().name(), member.getDisplayName());
    }

    @PostMapping("/logout")
    @ResponseBody
    public ResponseEntity<Void> logout(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader,
            HttpServletRequest request
    ) {
        try {
            if (authorizationHeader.startsWith("Bearer ")) {
                jwtTokenRevocationService.revoke(authorizationHeader.substring(7));
            }
        } finally {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
        }
        return ResponseEntity.noContent().build();
    }
}
