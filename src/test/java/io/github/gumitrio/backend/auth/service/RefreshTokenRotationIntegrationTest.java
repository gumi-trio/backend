package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.domain.RefreshToken;
import io.github.gumitrio.backend.auth.repository.RefreshTokenRepository;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 재발급을 실제 DB로 검증하는 통합 테스트.
 * 테스트 메서드에 @Transactional을 붙이지 않는다: 붙이면 테스트 전체가 한 트랜잭션이 되어
 * "재사용 감지 후 폐기가 롤백되지 않는지(noRollbackFor)"와 "동시 요청"을 실제처럼 확인할 수 없다.
 * 대신 만든 데이터는 @AfterEach에서 직접 지운다.
 */
@SpringBootTest
class RefreshTokenRotationIntegrationTest {

    @Autowired AuthService authService;
    @Autowired RefreshTokenService refreshTokenService;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired MemberRepository memberRepository;

    private Member member;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(
                Member.createLocal("rotation" + System.nanoTime() + "@test.com", "hashed", "테스트", null));
    }

    @AfterEach
    void tearDown() {
        refreshTokenRepository.deleteAll(tokensOfMember());
        memberRepository.delete(member);
    }

    private List<RefreshToken> tokensOfMember() {
        return refreshTokenRepository.findAll().stream()
                .filter(t -> t.getMember().getId().equals(member.getId()))
                .toList();
    }

    @Test
    @DisplayName("정상 재발급: 기존 토큰은 폐기되고 새 토큰이 활성으로 저장된다")
    void rotate() {
        String r1 = refreshTokenService.issue(member);

        String r2 = authService.refresh(r1).refreshToken();

        assertThat(r2).isNotEqualTo(r1);
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(r1)).orElseThrow().isRevoked()).isTrue();
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(r2)).orElseThrow().isRevoked()).isFalse();
    }

    @Test
    @DisplayName("이미 쓴 토큰을 다시 쓰면 401이 나가도 회원 토큰 전부 폐기는 DB에 남는다 (예외로 롤백되지 않음)")
    void reuseRevokesAllAndIsNotRolledBack() {
        String r1 = refreshTokenService.issue(member);
        String r2 = authService.refresh(r1).refreshToken(); // 정상 재발급 → r1 폐기, r2 활성

        assertThatThrownBy(() -> authService.refresh(r1))  // 폐기된 r1 재사용
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REFRESH_TOKEN_REUSED);

        // noRollbackFor가 없으면 예외 때문에 폐기가 취소되어 r2가 활성으로 남는다
        assertThat(tokensOfMember()).allMatch(RefreshToken::isRevoked);
        assertThatThrownBy(() -> authService.refresh(r2))   // 정상이던 r2도 더는 못 씀
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REFRESH_TOKEN_REUSED);
    }

    @Test
    @DisplayName("로그아웃한 토큰으로 재발급하면 401(REFRESH_TOKEN_REUSED)")
    void refreshAfterLogout() {
        String raw = refreshTokenService.issue(member);

        authService.logout(raw);

        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(raw)).orElseThrow().isRevoked()).isTrue();
        // 폐기된 토큰이 다시 들어온 것이므로 재사용으로 판단 (탈취된 쿠키가 로그아웃 뒤에 쓰인 경우와 구분할 수 없음)
        assertThatThrownBy(() -> authService.refresh(raw))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REFRESH_TOKEN_REUSED);
    }

    @Test
    @DisplayName("같은 토큰으로 동시에 두 번 재발급하면 한 요청만 성공하고 다른 하나는 REFRESH_TOKEN_REUSED")
    void concurrentRefresh() throws Exception {
        String raw = refreshTokenService.issue(member);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1); // 두 요청을 최대한 같은 순간에 출발시킴
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    authService.refresh(raw);
                    return "SUCCESS";
                } catch (BusinessException e) {
                    return e.getErrorCode().name();
                }
            }));
        }
        start.countDown();

        List<String> outcomes = new ArrayList<>();
        for (Future<String> result : results) {
            outcomes.add(result.get());
        }
        pool.shutdown();

        assertThat(outcomes).containsExactlyInAnyOrder("SUCCESS", "REFRESH_TOKEN_REUSED");
    }
}
