package io.github.gumitrio.backend.auth.dto;

// 로컬 테스트용 토큰 응답. 명세상 expiresIn 없이 토큰만 돌려줌 (Swagger Authorize에 넣어 사용)
public record DevTokenResponse(
        String accessToken
) {
}
