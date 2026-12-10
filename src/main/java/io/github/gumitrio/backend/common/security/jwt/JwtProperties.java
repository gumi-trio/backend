package io.github.gumitrio.backend.common.security.jwt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * app.jwt.* 설정값을 담는 객체.
 * 1. 프로필이 읽을 파일을 정함 (local → application.yaml + application-local.yaml)
 * 2. 스프링이 모든 출처를 우선순위대로 합쳐 Environment를 만듦
 * 3. app.jwt.*만 꺼내 이름 맞추기 → 타입 변환 → 생성 → 검증(@Validated)을 거쳐 객체로 만듦
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties (
        @NotBlank String secret,
        @NotNull Duration accessTokenExpiration,
        @NotNull Duration refreshTokenExpiration // Access와 Refresh 만료를 한곳에서 관리
){
}
