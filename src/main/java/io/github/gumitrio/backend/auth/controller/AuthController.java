package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RequestMapping("/api/auth")
@RestController
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/signup") //회원가입
    public ResponseEntity<SignupResponse> signUp(@Valid @RequestBody SignupRequest request){ // @Valid를 통해 검증(@Email, @AssertTrue 등) 활성화
        return ResponseEntity.status(HttpStatus.CREATED)
                             .body(authService.signup(request));
    }

    @PostMapping("/login") //jwt 로그인
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request){ // @Valid를 통해 검증(@NotBlank, @Email) 활성화
        return ResponseEntity.ok(authService.jwtLogin(request));
    }
}
