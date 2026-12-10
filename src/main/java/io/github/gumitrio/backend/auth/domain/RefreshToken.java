package io.github.gumitrio.backend.auth.domain;

import io.github.gumitrio.backend.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import static jakarta.persistence.FetchType.LAZY;

/**
 * Refresh Token. 원문은 쿠키로만 주고 DB에는 SHA-256 해시만 저장한다.
 * 해시로 저장하는 이유: DB가 유출돼도 해시로는 쿠키 값을 되돌릴 수 없어 공격자가 재발급을 받을 수 없음.
 * 로그인할 때마다 행이 하나 생기고(기기별), 재발급하면 기존 행은 revoked = true로 폐기한다(rotation).
 * 폐기된 행은 재사용 감지에 쓰므로 바로 지우지 않는다.
 *
 * uk_refresh_token_hash: 같은 해시가 두 번 저장되지 않게. 해시로 토큰을 찾으므로 검색도 빨라짐.
 * idx_refresh_token_member: 재사용 감지 때 "그 회원의 토큰 전부 폐기"를 빠르게.
 */
@Entity
@Table(name = "refresh_token",
        uniqueConstraints = @UniqueConstraint(name = "uk_refresh_token_hash", columnNames = "token_hash"),
        indexes = @Index(name = "idx_refresh_token_member", columnList = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refresh_token_id")
    private Long id;

    @ManyToOne(fetch = LAZY) // @ManyToOne은 기본값이 EAGER(즉시 로딩), 재발급에서 필요한 건 대부분 토큰 정보(폐기 여부, 만료)와 회원 ID이기에 1+N을 방지
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean revoked;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 새 Refresh Token 발급. 원문이 아니라 해시를 받는다
    public static RefreshToken issue(Member member, String tokenHash, LocalDateTime expiresAt) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.member = member;
        refreshToken.tokenHash = tokenHash;
        refreshToken.expiresAt = expiresAt;
        refreshToken.revoked = false;
        refreshToken.createdAt = LocalDateTime.now();
        return refreshToken;
    }

    // 재발급 때 만료 확인. 현재 시각을 인자로 받아 테스트에서 시간을 정할 수 있게 함
    public boolean isExpired(LocalDateTime now) {
        return expiresAt.isBefore(now);
    }
}
