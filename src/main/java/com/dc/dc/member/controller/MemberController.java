package com.dc.dc.member.controller;

import com.dc.dc.member.dto.IdAvailabilityResponse;
import com.dc.dc.member.service.MemberService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping("/id-availability")
    public IdAvailabilityResponse checkLoginIdAvailability(@RequestParam String loginId) {
        return memberService.checkLoginIdAvailability(loginId);
    }
}
