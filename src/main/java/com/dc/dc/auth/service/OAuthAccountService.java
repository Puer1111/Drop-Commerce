package com.dc.dc.auth.service;

import com.dc.dc.auth.entity.OAuthAccount;
import com.dc.dc.auth.entity.OAuthProvider;
import com.dc.dc.auth.repository.OAuthAccountRepository;
import com.dc.dc.member.entity.Member;
import com.dc.dc.member.entity.MemberRole;
import com.dc.dc.member.repository.MemberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
public class OAuthAccountService {

    private final OAuthAccountRepository oauthAccountRepository;
    private final MemberRepository memberRepository;

    public OAuthAccountService(
            OAuthAccountRepository oauthAccountRepository,
            MemberRepository memberRepository
    ) {
        this.oauthAccountRepository = oauthAccountRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional
    public Member findOrCreateKakaoMember(String providerUserId, String providerNickname, String providerEmail) {
        return oauthAccountRepository.findByProviderAndProviderUserId(OAuthProvider.KAKAO, providerUserId)
                .map(OAuthAccount::getMember)
                .orElseGet(() -> createKakaoMember(providerUserId, providerNickname, providerEmail));
    }

    @Transactional(readOnly = true)
    public Member findKakaoMember(String providerUserId) {
        return oauthAccountRepository.findByProviderAndProviderUserId(OAuthProvider.KAKAO, providerUserId)
                .map(OAuthAccount::getMember)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "카카오 계정 연결 정보를 찾을 수 없습니다."));
    }

    private Member createKakaoMember(String providerUserId, String providerNickname, String providerEmail) {
        String displayName = normalizeDisplayName(providerNickname);
        String email = normalizeEmail(providerEmail);
        if (email != null && memberRepository.existsByEmailIgnoreCase(email)) {
            email = null;
        }

        Member member = memberRepository.saveAndFlush(
                new Member(displayName, email, MemberRole.USER, null, null, null)
        );
        oauthAccountRepository.save(new OAuthAccount(member, OAuthProvider.KAKAO, providerUserId));
        return member;
    }

    private static String normalizeDisplayName(String providerNickname) {
        if (providerNickname == null || providerNickname.isBlank()) {
            return "카카오 회원";
        }
        String displayName = providerNickname.trim();
        return displayName.length() <= 50 ? displayName : "카카오 회원";
    }

    private static String normalizeEmail(String providerEmail) {
        if (providerEmail == null || providerEmail.isBlank()) {
            return null;
        }
        return providerEmail.trim().toLowerCase(Locale.ROOT);
    }
}
