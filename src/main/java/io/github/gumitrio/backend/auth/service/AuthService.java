package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.domain.RefreshToken;
import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.auth.repository.RefreshTokenRepository;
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

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenRepository refreshTokenRepository;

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

    /**
     * 토큰 재발급(rotation). Refresh Token 쿠키로 새 Access Token과 새 Refresh Token을 발급하고 기존 토큰은 폐기한다.
     * noRollbackFor: 재사용 감지 때 "회원 토큰 전부 폐기"를 한 뒤 예외를 던지는데,
     * 기본 설정이면 예외 때문에 트랜잭션이 롤백되어 폐기까지 취소된다. 그래서 BusinessException은 롤백하지 않는다.
     * (예외를 던지는 다른 경로는 DB를 바꾸지 않으므로 롤백하지 않아도 남는 변경이 없다)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult refresh(String rawRefreshToken) {
        // 1. 쿠키 값 존재 여부 확인
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 2. SHA-256 해시 변환 후 DB 조회 (DB에는 해시만 있으므로 원문 그대로는 찾을 수 없음)
        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(rawRefreshToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        // 폐기 쿼리(clearAutomatically)가 메모리를 비워 storedToken이 분리되므로, 회원 ID를 먼저 꺼내 둠
        Long memberId = storedToken.getMember().getId();

        // 3. 이미 폐기된 토큰 재사용 감지 → 탈취로 보고 해당 회원 토큰 전체 폐기
        if (storedToken.isRevoked()) {
            refreshTokenRepository.revokeAllByMemberId(memberId);
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED);
        }

        // 4. 만료 여부 확인
        if (storedToken.isExpired(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 5. 기존 토큰 원자적 폐기 (0행이면 같은 토큰으로 동시에 들어온 요청이 먼저 폐기함 → 재사용으로 처리)
        int updatedRows = refreshTokenRepository.revokeIfActive(storedToken.getId());
        if (updatedRows == 0) {
            refreshTokenRepository.revokeAllByMemberId(memberId);
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED);
        }

        // 6. 회원 조회 및 새 Access Token + 새 Refresh Token 발급 (권한은 회원의 현재 권한)
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        String newAccessToken = jwtProvider.createAccessToken(member.getId(), member.getRole());
        String newRefreshToken = refreshTokenService.issue(member);

        LoginResponse response = new LoginResponse(
                newAccessToken,
                jwtProvider.getExpiresInSeconds()
        );

        // 7. 본문용 LoginResponse + 새 Refresh Token 원문 반환
        return new LoginResult(response, newRefreshToken);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        Optional.ofNullable(rawRefreshToken)
                .filter(token -> !token.isBlank()) // 1. null이거나 공백/빈 문자열이면 비어있는 Optional로 전환
                .map(RefreshTokenService::hash)     // 2-1. 원문 → SHA-256 해시
                .flatMap(refreshTokenRepository::findByTokenHash) // 2-2. Optional을 반환하므로 flatMap 사용
                .ifPresent(token -> refreshTokenRepository.revokeIfActive(token.getId())); // 3. 찾았을 때만 호출, 반환값 무시
    }
}
