package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.dto.DevTokenRequest;
import io.github.gumitrio.backend.auth.dto.DevTokenResponse;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 로컬 테스트용 토큰 발급. local 프로필에서만 빈이 만들어지므로 다른 프로필(운영)에서는 경로 자체가 없음(404)
// 통합(12/8~9) 뒤 임시 헤더(X-Test-Member-Id)를 대신해 쓰므로 삭제하지 않음
@Profile("local")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dev")
public class DevTokenController {
    private final MemberRepository memberRepository;
    private final JwtProvider jwtProvider;

    // 비밀번호 없이 회원 ID와 권한을 지정해 Access Token 발급 (ADMIN 토큰도 받을 수 있음)
    @PostMapping("/token")
    public DevTokenResponse provideDevToken(@Valid @RequestBody DevTokenRequest request){
        // 토큰의 회원 ID는 @LoginMember로 쓰이므로 실제로 있는 회원이어야 함
        if(!memberRepository.existsById(request.memberId())){
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        String accessToken = jwtProvider.createAccessToken(request.memberId(), request.role());
        return new DevTokenResponse(accessToken);
    }
}
