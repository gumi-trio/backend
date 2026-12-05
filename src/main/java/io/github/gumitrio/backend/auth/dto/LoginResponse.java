package io.github.gumitrio.backend.auth.dto;

//토큰 응답 DTO
//서버에서 발급하는 값이라 검증 필요없음
public record LoginResponse(
        String accessToken,
        long expiresIn // 초 단위 만료 시간. 만료 직전에 재발급(/api/auth/refresh)을 요청하는 데 사용
) {
}
