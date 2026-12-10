package io.github.gumitrio.backend.common.security.jwt;

import io.github.gumitrio.backend.member.domain.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JwtProvider 단위 테스트. 스프링 없이 JwtProperties를 직접 만들어 토큰 생성·검증만 확인한다.
 */
class JwtProviderTest {

    // 32바이트(256비트) Base64 키. HS256 최소 길이
    private static final String SECRET = Base64.getEncoder().encodeToString("test-secret-key-for-jwt-32bytes!".getBytes());
    private static final String OTHER_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private final JwtProvider jwtProvider = new JwtProvider(new JwtProperties(SECRET, Duration.ofMinutes(30), Duration.ofDays(14)));

    @Test
    @DisplayName("토큰을 만들고 검증하면 회원 ID(sub)와 권한(role)이 그대로 나온다")
    void createAndParse() {
        String token = jwtProvider.createAccessToken(7L, Role.ADMIN);

        Claims claims = jwtProvider.parse(token);

        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("만료 시각은 발급 시각 + 설정한 만료 시간(30분)이다")
    void expiration() {
        Claims claims = jwtProvider.parse(jwtProvider.createAccessToken(7L, Role.USER));

        long seconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertThat(seconds).isEqualTo(1800);
        assertThat(jwtProvider.getExpiresInSeconds()).isEqualTo(1800);
    }

    @Test
    @DisplayName("만료된 토큰은 ExpiredJwtException")
    void expiredToken() {
        // 만료 시간을 음수로 두어 이미 만료된 토큰을 만든다
        JwtProvider expiredProvider = new JwtProvider(new JwtProperties(SECRET, Duration.ofSeconds(-1), Duration.ofDays(14)));
        String expired = expiredProvider.createAccessToken(7L, Role.USER);

        assertThatThrownBy(() -> jwtProvider.parse(expired))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰은 SignatureException")
    void otherKey() {
        JwtProvider otherProvider = new JwtProvider(new JwtProperties(OTHER_SECRET, Duration.ofMinutes(30), Duration.ofDays(14)));
        String forged = otherProvider.createAccessToken(1L, Role.ADMIN);

        assertThatThrownBy(() -> jwtProvider.parse(forged))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    @DisplayName("내용(회원 ID·권한)을 바꿔치기한 토큰은 서명이 맞지 않아 SignatureException")
    void tamperedPayload() {
        String[] parts = jwtProvider.createAccessToken(7L, Role.USER).split("[.]");
        String fakePayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"role\":\"ADMIN\"}".getBytes());
        String tampered = parts[0] + "." + fakePayload + "." + parts[2];

        assertThatThrownBy(() -> jwtProvider.parse(tampered))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    @DisplayName("형식이 깨진 토큰은 MalformedJwtException (JwtException 계열이라 필터에서 함께 처리됨)")
    void malformedToken() {
        assertThatThrownBy(() -> jwtProvider.parse("abc"))
                .isInstanceOf(MalformedJwtException.class)
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("빈 문자열은 JwtException이 아니라 IllegalArgumentException (필터가 parse 전에 걸러야 하는 이유)")
    void blankToken() {
        assertThatThrownBy(() -> jwtProvider.parse(""))
                .isInstanceOf(IllegalArgumentException.class)
                .isNotInstanceOf(JwtException.class);
    }
}
