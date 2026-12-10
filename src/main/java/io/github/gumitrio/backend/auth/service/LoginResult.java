package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.dto.LoginResponse;

/**
 * 로그인 결과를 서비스 → 컨트롤러로 넘기는 내부용 객체.
 * response는 응답 본문으로, refreshToken(원문)은 Set-Cookie 헤더로 나간다.
 * Refresh Token을 본문(LoginResponse)에 넣으면 자바스크립트가 읽을 수 있어 HttpOnly 쿠키의 의미가 없어지므로 분리한다.
 */
public record LoginResult(
        LoginResponse response,
        String refreshToken
) {
}
