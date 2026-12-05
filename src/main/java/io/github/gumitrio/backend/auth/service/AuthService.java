package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public SignupResponse signup(SignupRequest request){
        // 이메일 중복 가입 방지
        if (memberRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        Member member = Member.createLocal(request.email(), encodedPassword, request.name(), request.toAddress()); // 규칙에 맞는 회원 객체를 메모리에 만듦

        try{
            // save는 INSERT를 트랜잭션 끝(커밋 시점)까지 미룰 수 있어서, 예외가 이 메서드의 try-catch 밖에서 발생. saveAndFlush는 그 자리에서 바로 INSERT해서 예외를 잡을 수 있다.
            memberRepository.saveAndFlush(member); // DB에 INSERT, 번호를 받아 객체에 채움
        }catch(DataIntegrityViolationException e){
            // existsByEmail 검사와 INSERT 사이에 같은 이메일이 먼저 가입된 경우 (동시 가입)
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        return SignupResponse.from(member); // 필요한 값(ID)만 응답 DTO로 변환
    }

    // 실패 이유(이메일 없음, 구글 회원, 비밀번호 틀림)를 구분하지 않고 모두 LOGIN_FAILED: 가입 여부가 드러나지 않게
    @Transactional(readOnly = true)
    public Member authenticate(LoginRequest request) {
        Member member = memberRepository.findByEmail(request.email()).orElse(null);

        if(member == null) throw new BusinessException(ErrorCode.LOGIN_FAILED); // DB에 존재하지 않음
        if(member.getProvider() != Provider.LOCAL) throw new BusinessException(ErrorCode.LOGIN_FAILED); // 이메일 로그인은 LOCAL 회원 전용. 구글 가입 회원은 비밀번호가 없으므로 막음
        if (!passwordEncoder.matches(request.password(), member.getPassword())) { // 평문, 해시로 검사, 평문은 사용자 입력한 비밀번호, 해시는 DB에 저장된 BCrypt 해시
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        return member;
    }

    // 이메일 로그인: Access Token(본문) + Refresh Token(쿠키용 원문)을 함께 발급
    @Transactional // DB에 Refresh Token을 저장해야 하므로 readOnly = true 제거 필수
    public LoginResult jwtLogin(LoginRequest request) {
        Member member = authenticate(request);
        String accessToken = jwtProvider.createAccessToken(member.getId(), member.getRole());
        String refreshToken = refreshTokenService.issue(member); // DB에는 해시만 저장, 원문은 쿠키로

        LoginResponse response = new LoginResponse(
                accessToken,
                jwtProvider.getExpiresInSeconds() // Access Token 만료까지 남은 초(1800)
        );

        return new LoginResult(response, refreshToken);
    }
}
