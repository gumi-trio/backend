package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.domain.RefreshToken;
import io.github.gumitrio.backend.auth.repository.RefreshTokenRepository;
import io.github.gumitrio.backend.common.security.jwt.JwtProperties;
import io.github.gumitrio.backend.member.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh Token 발급·해시 담당.
 * 원문(무작위 문자열)은 쿠키로만 내보내고, DB에는 SHA-256 해시만 저장한다.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32; // 256비트 무작위 값. 추측이 사실상 불가능한 길이

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties; // refreshTokenExpiration(14일)을 읽기 위해

    // 보안용 난수 생성기. 일반 Random은 다음 값을 예측할 수 있어 토큰에 쓰면 안 됨
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 새 Refresh Token을 발급한다. DB에는 해시를 저장하고, 쿠키에 넣을 원문을 돌려준다.
     */
    @Transactional
    public String issue(Member member) {
        String rawToken = generateRawToken();
        LocalDateTime expiresAt = LocalDateTime.now().plus(jwtProperties.refreshTokenExpiration());

        refreshTokenRepository.save(RefreshToken.issue(member, hash(rawToken), expiresAt));

        return rawToken; // 원문은 DB 어디에도 남지 않고 쿠키로만 전달됨
    }

    /**
     * 쿠키 값(원문) → SHA-256 → 16진수 64자. 저장할 때와 재발급 때 조회할 때 똑같이 쓴다.
     * 같은 원문은 항상 같은 해시가 나오므로 해시로 DB에서 찾을 수 있다.
     */
    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256"); //MessageDigest는 Java에 기본으로 들어 있는 "해시를 계산해 주는 도구", 데이터를 넣으면 고정된 길이의 "지문(digest)"을 돌려줌
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)); // 32바이트, 원문을 넣고 지문(32바이트)을 받음
            return HexFormat.of().formatHex(hashed);                                  // 64자 문자열, 바이트를 16진수 문자열 64자로 바꿈
        } catch (NoSuchAlgorithmException e) {
            // SHA-256은 모든 Java 구현에 반드시 들어 있어 실제로는 일어나지 않음
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }

    // 32바이트 무작위 값 → URL에 안전한 Base64 문자열(43자). 쿠키 값에 그대로 넣을 수 있음
    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
