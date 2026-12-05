package io.github.gumitrio.backend.auth.repository;

import io.github.gumitrio.backend.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // 쿠키 값의 해시로 토큰 찾기 (token_hash는 유니크라 최대 1건)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // 재발급(rotation): 아직 폐기되지 않은 토큰만 폐기. 바뀐 행 수를 돌려줌
    // 1이면 이 요청이 폐기에 성공, 0이면 이미 폐기됨(재사용 또는 동시 재발급) → 재사용으로 처리
    // flushAutomatically = true, UPDATE 전에 쌓인 변경을 먼저 DB로, clearAutomatically = true, UPDATE 후에 메모리를 비움
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken r set r.revoked = true where r.id = :id and r.revoked = false")
    int revokeIfActive(@Param("id") Long id);

    // 재사용 감지: 그 회원의 살아 있는 토큰을 모두 폐기. 폐기한 행 수를 돌려줌
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken r set r.revoked = true where r.member.id = :memberId and r.revoked = false")
    int revokeAllByMemberId(@Param("memberId") Long memberId);
}
