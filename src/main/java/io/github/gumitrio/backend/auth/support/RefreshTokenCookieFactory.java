package io.github.gumitrio.backend.auth.support;

import io.github.gumitrio.backend.common.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenCookieFactory {

    public static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";
    private static final String COOKIE_PATH = "/api/auth";

    private final JwtProperties jwtProperties;

    public ResponseCookie create(String rawToken) { // Refresh Cookie 생성
        return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, rawToken)
                .httpOnly(true) // Js로 읽을 수 없게, XSS 방지
                .secure(true) // https로만 전송. localhost는 브라우저가 예외로 허용해서 로컬에서도 동작
                .sameSite("Strict") // 다른 사이트에서 시작된 요청에는 쿠키를 안 붙임, CSRF 방지
                .path(COOKIE_PATH) // /api/auth/... 요청에만 쿠키가 실림 → 주문 같은 다른 API에는 토큰이 돌아다니지 않음
                .maxAge(jwtProperties.refreshTokenExpiration())
                .build();
    }

    public ResponseCookie expire() { // Refresh Cookie 삭제(로그아웃용): 같은 이름·경로에 Max-Age=0을 보내면 브라우저가 지움
        return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(0)
                .build();
    }
}
