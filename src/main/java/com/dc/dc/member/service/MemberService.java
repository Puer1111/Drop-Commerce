package com.dc.dc.member.service;

import com.dc.dc.member.dto.IdAvailabilityResponse;
import com.dc.dc.member.dto.LoginRequest;
import com.dc.dc.member.dto.LoginResponse;
import com.dc.dc.member.dto.MemberDetailResponse;
import com.dc.dc.member.dto.SignupRequest;
import com.dc.dc.member.dto.SignupResponse;
import com.dc.dc.auth.entity.LocalCredential;
import com.dc.dc.auth.repository.LocalCredentialRepository;
import com.dc.dc.member.entity.Member;
import com.dc.dc.member.entity.MemberRole;
import com.dc.dc.member.repository.MemberRepository;
import com.dc.dc.common.security.JwtTokenService;
import com.dc.dc.common.validation.MemberAddressValidator;
import com.dc.dc.common.validation.DisplayNameValidator;
import com.dc.dc.mail.store.EmailVerificationStore;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class MemberService {

    private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[A-Za-z0-9]{4,20}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final MemberRepository memberRepository;
    private final LocalCredentialRepository localCredentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final EmailVerificationStore emailVerificationStore;

    public MemberService(
            MemberRepository memberRepository,
            LocalCredentialRepository localCredentialRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            EmailVerificationStore emailVerificationStore
    ) {
        this.memberRepository = memberRepository;
        this.localCredentialRepository = localCredentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.emailVerificationStore = emailVerificationStore;
    }

    public IdAvailabilityResponse checkLoginIdAvailability(String loginIdInput) {
        if (loginIdInput == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디를 입력해 주세요.");
        }

        String loginId = loginIdInput.trim();
        if (!LOGIN_ID_PATTERN.matcher(loginId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디는 영문과 숫자 4~20자로 입력해 주세요.");
        }

        boolean available = !localCredentialRepository.existsByLoginIdIgnoreCase(loginId);
        return new IdAvailabilityResponse(
                available,
                available ? "사용 가능합니다." : "중복된 아이디입니다."
        );
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        if (request == null || request.loginId() == null || request.loginId().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디와 비밀번호를 입력해 주세요.");
        }

        LocalCredential credential = localCredentialRepository.findByLoginIdIgnoreCase(request.loginId().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다."));

        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다.");
        }

        Member member = credential.getMember();
        return jwtTokenService.issue(
                credential.getLoginId(),
                "ROLE_" + member.getRole().name(),
                member.getDisplayName()
        );
    }

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회원가입 정보를 입력해 주세요.");
        }

        String loginId = request.loginId() == null ? "" : request.loginId().trim();
        String email = request.email() == null ? "" : request.email().trim().toLowerCase(Locale.ROOT);
        String password = request.password() == null ? "" : request.password();
        MemberAddressValidator.Address address = MemberAddressValidator.validateAndNormalize(
                request.postcode(), request.roadAddress(), request.detailAddress()
        );

        if (!LOGIN_ID_PATTERN.matcher(loginId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "아이디는 영문과 숫자 4~20자로 입력해 주세요.");
        }
        if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "올바른 이메일 주소를 입력해 주세요.");
        }
        if (password.length() < 8 || password.codePoints().noneMatch(MemberService::isSpecialCharacter)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 특수문자를 포함해 8자 이상이어야 합니다.");
        }
        if (!emailVerificationStore.isVerified(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "가입 전에 이메일 인증을 완료해 주세요.");
        }
        if (localCredentialRepository.existsByLoginIdIgnoreCase(loginId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.");
        }
        if (memberRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 가입된 이메일입니다.");
        }

        Member member = new Member(
                loginId,
                email,
                MemberRole.USER,
                address.postcode(),
                address.roadAddress(),
                address.detailAddress()
        );
        try {
            member = memberRepository.saveAndFlush(member);
            localCredentialRepository.saveAndFlush(
                    new LocalCredential(member, loginId, passwordEncoder.encode(password))
            );
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "아이디 또는 이메일이 이미 사용 중입니다.");
        }
        return new SignupResponse("회원가입이 완료되었습니다.");
    }

    @Transactional(readOnly = true)
    public MemberDetailResponse getMemberDetailByLoginId(String loginId) {
        LocalCredential credential = localCredentialRepository.findByLoginIdIgnoreCase(loginId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));
        return getMemberDetail(credential.getMember(), credential.getLoginId(), "일반 회원");
    }

    @Transactional(readOnly = true)
    public MemberDetailResponse getMemberDetailById(Long memberId, String loginId, String accountType) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));
        return getMemberDetail(member, loginId, accountType);
    }

    private MemberDetailResponse getMemberDetail(Member member, String loginId, String accountType) {
        return new MemberDetailResponse(
                member.getDisplayName(),
                accountType,
                loginId,
                member.getEmail(),
                member.getPostcode(),
                member.getRoadAddress(),
                member.getDetailAddress()
        );
    }

    @Transactional
    public Member updateProfileByLoginId(
            String loginId,
            String displayName,
            String postcode,
            String roadAddress,
            String detailAddress
    ) {
        LocalCredential credential = localCredentialRepository.findByLoginIdIgnoreCase(loginId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));
        return updateProfile(credential.getMember(), displayName, postcode, roadAddress, detailAddress);
    }

    @Transactional
    public Member updateProfileById(
            Long memberId,
            String displayName,
            String postcode,
            String roadAddress,
            String detailAddress
    ) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));
        return updateProfile(member, displayName, postcode, roadAddress, detailAddress);
    }

    private Member updateProfile(
            Member member,
            String displayName,
            String postcode,
            String roadAddress,
            String detailAddress
    ) {
        String normalizedDisplayName = DisplayNameValidator.validateAndNormalize(displayName);
        MemberAddressValidator.Address address = MemberAddressValidator.validateAndNormalize(
                postcode, roadAddress, detailAddress
        );
        member.updateDisplayName(normalizedDisplayName);
        member.updateAddress(address.postcode(), address.roadAddress(), address.detailAddress());
        return member;
    }

    private static boolean isSpecialCharacter(int codePoint) {
        int type = Character.getType(codePoint);
        return switch (type) {
            case Character.CONNECTOR_PUNCTUATION,
                    Character.DASH_PUNCTUATION,
                    Character.START_PUNCTUATION,
                    Character.END_PUNCTUATION,
                    Character.INITIAL_QUOTE_PUNCTUATION,
                    Character.FINAL_QUOTE_PUNCTUATION,
                    Character.OTHER_PUNCTUATION,
                    Character.MATH_SYMBOL,
                    Character.CURRENCY_SYMBOL,
                    Character.MODIFIER_SYMBOL,
                    Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }
}
