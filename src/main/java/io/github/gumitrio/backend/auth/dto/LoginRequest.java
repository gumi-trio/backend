package io.github.gumitrio.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest (
        @NotBlank @Email String email,
        @NotBlank String password // 회원가입과 달리 로그인이라 길이 제한은 진행하지 않음
){
}
