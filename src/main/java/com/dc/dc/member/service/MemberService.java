package com.dc.dc.member.service;

import com.dc.dc.member.dto.IdAvailabilityResponse;
import com.dc.dc.member.repository.MemberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

@Service
public class MemberService {

    private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[A-Za-z0-9]{4,20}$");

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    public IdAvailabilityResponse checkLoginIdAvailability(String loginIdInput) {
        if (loginIdInput == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디를 입력해 주세요.");
        }

        String loginId = loginIdInput.trim();
        if (!LOGIN_ID_PATTERN.matcher(loginId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디는 영문과 숫자 4~20자로 입력해 주세요.");
        }

        boolean available = !memberRepository.existsByLoginIdIgnoreCase(loginId);
        return new IdAvailabilityResponse(
                available,
                available ? "사용 가능합니다." : "중복된 아이디입니다."
        );
    }
}
