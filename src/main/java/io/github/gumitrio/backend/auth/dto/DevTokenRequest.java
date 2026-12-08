package io.github.gumitrio.backend.auth.dto;

import io.github.gumitrio.backend.member.domain.Role;
import jakarta.validation.constraints.NotNull;

// 로컬 테스트용 토큰 요청 (POST /api/dev/token, local 전용)
// role은 DB 회원의 권한과 상관없이 원하는 권한으로 지정. "USER"·"ADMIN" 외의 값은 변환 실패로 400
public record DevTokenRequest(
        @NotNull Long memberId,
        @NotNull Role role
) {
}
