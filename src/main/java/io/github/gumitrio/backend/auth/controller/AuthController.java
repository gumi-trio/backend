package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.auth.service.AuthService;
import io.github.gumitrio.backend.auth.service.LoginResult;
import io.github.gumitrio.backend.auth.support.RefreshTokenCookieFactory;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import static io.github.gumitrio.backend.auth.support.RefreshTokenCookieFactory.REFRESH_TOKEN_COOKIE_NAME;

@RequestMapping("/api/auth")
@RestController
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    @PostMapping("/signup") //회원가입
    public ResponseEntity<SignupResponse> signUp(@Valid @RequestBody SignupRequest request){ // @Valid를 통해 검증(@Email, @AssertTrue 등) 활성화
        return ResponseEntity.status(HttpStatus.CREATED)
                             .body(authService.signup(request));
    }

    @PostMapping("/login") //jwt 로그인
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request){ // @Valid를 통해 검증(@NotBlank, @Email) 활성화
        LoginResult result = authService.jwtLogin(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.create(result.refreshToken()).toString()) // Refresh Token은 쿠키로
                .body(result.response()); // Access Token은 본문으로
    }

    // 토큰 재발급(rotation). 요청 본문 없이 refresh_token 쿠키만 사용 (브라우저가 자동으로 보냄)
    // required = false: 쿠키가 없을 때 스프링 기본 400 대신 서비스에서 401 INVALID_REFRESH_TOKEN으로 응답하기 위해
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @CookieValue(name = REFRESH_TOKEN_COOKIE_NAME, required = false) String refreshToken) {
        LoginResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.create(result.refreshToken()).toString()) // 새 Refresh Token으로 쿠키 교체
                .body(result.response()); // 새 Access Token
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_TOKEN_COOKIE_NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString()) // Max-Age=0 쿠키로 브라우저의 Refresh Token 쿠키 삭제
                .build();
    }
}
