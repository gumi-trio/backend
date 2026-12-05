package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.domain.Role;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * AuthService 단위 테스트. DB와 스프링 없이 MemberRepository·PasswordEncoder를 가짜(Mock)로 두고
 * 서비스의 규칙(중복 확인, 암호화, 로그인 실패 처리)만 검증한다.
 */
@ExtendWith(MockitoExtension.class) // 스프링을 띄우지 않고 Mockito만 사용
class AuthServiceTest {

    @Mock
    MemberRepository memberRepository; // 가짜 리포지토리: 호출 결과를 테스트에서 정함

    @Mock
    PasswordEncoder passwordEncoder; // 가짜 암호화기: BCrypt를 실제로 돌리지 않음

    @Mock
    JwtProvider jwtProvider; // 가짜 토큰 발급기: 로그인 테스트에서 발급 결과를 정함

    @Mock
    RefreshTokenService refreshTokenService; // 가짜 Refresh Token 발급기: DB 없이 원문만 돌려줌

    @InjectMocks
    AuthService authService; // 위 가짜들을 생성자로 주입받은 진짜 AuthService

    private static final String EMAIL = "user@example.com";
    private static final String RAW_PASSWORD = "password1234";
    private static final String HASHED_PASSWORD = "$2a$10$hashed";

    @Nested
    @DisplayName("회원가입")
    class Signup {

        @Test
        @DisplayName("성공: 비밀번호를 암호화해 LOCAL·USER 회원으로 저장하고 회원 ID를 돌려준다")
        void success() {
            SignupRequest request = new SignupRequest(EMAIL, RAW_PASSWORD, "홍길동", "서울", "테헤란로 1", "06234");
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false);
            given(passwordEncoder.encode(RAW_PASSWORD)).willReturn(HASHED_PASSWORD);
            // 실제 DB처럼 저장할 때 ID가 채워지도록 흉내 냄
            given(memberRepository.saveAndFlush(any(Member.class))).willAnswer(invocation -> {
                Member saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", 1L);
                return saved;
            });

            SignupResponse response = authService.signup(request);

            assertThat(response.memberId()).isEqualTo(1L);

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).saveAndFlush(captor.capture());
            Member saved = captor.getValue();
            assertThat(saved.getEmail()).isEqualTo(EMAIL);
            assertThat(saved.getPassword()).isEqualTo(HASHED_PASSWORD); // 평문이 아니라 해시가 저장됨
            assertThat(saved.getProvider()).isEqualTo(Provider.LOCAL);
            assertThat(saved.getRole()).isEqualTo(Role.USER);
            assertThat(saved.getAddress().getCity()).isEqualTo("서울");
        }

        @Test
        @DisplayName("주소를 빈 문자열로 보내면 주소 없이(null) 저장한다")
        void blankAddressSavedAsNull() {
            SignupRequest request = new SignupRequest(EMAIL, RAW_PASSWORD, "홍길동", "", "", "");
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false);
            given(passwordEncoder.encode(RAW_PASSWORD)).willReturn(HASHED_PASSWORD);

            authService.signup(request);

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getAddress()).isNull();
        }

        @Test
        @DisplayName("이미 가입된 이메일이면 DUPLICATE_EMAIL, 암호화·저장을 하지 않는다")
        void duplicateEmail() {
            SignupRequest request = new SignupRequest(EMAIL, RAW_PASSWORD, "홍길동", null, null, null);
            given(memberRepository.existsByEmail(EMAIL)).willReturn(true);

            assertThatThrownBy(() -> authService.signup(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);

            verify(passwordEncoder, never()).encode(anyString()); // 중복이면 느린 BCrypt를 돌리지 않음
            verify(memberRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("동시 가입으로 저장 중 유니크 제약에 걸리면 DUPLICATE_EMAIL")
        void concurrentDuplicate() {
            SignupRequest request = new SignupRequest(EMAIL, RAW_PASSWORD, "홍길동", null, null, null);
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false); // 검사는 통과했지만
            given(passwordEncoder.encode(RAW_PASSWORD)).willReturn(HASHED_PASSWORD);
            given(memberRepository.saveAndFlush(any(Member.class)))        // 그사이 다른 요청이 먼저 저장함
                    .willThrow(new DataIntegrityViolationException("uk_member_email"));

            assertThatThrownBy(() -> authService.signup(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
        }
    }

    @Nested
    @DisplayName("이메일 로그인 검증")
    class Authenticate {

        private final LoginRequest request = new LoginRequest(EMAIL, RAW_PASSWORD);

        @Test
        @DisplayName("성공: 비밀번호가 맞으면 회원을 돌려준다")
        void success() {
            Member member = Member.createLocal(EMAIL, HASHED_PASSWORD, "홍길동", null);
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.of(member));
            given(passwordEncoder.matches(RAW_PASSWORD, HASHED_PASSWORD)).willReturn(true); // (평문, 해시) 순서

            assertThat(authService.authenticate(request)).isSameAs(member);
        }

        @Test
        @DisplayName("없는 이메일이면 LOGIN_FAILED")
        void emailNotFound() {
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.empty());

            assertThatThrownBy(() -> authService.authenticate(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        }

        @Test
        @DisplayName("구글 가입 회원이면 비밀번호 비교 없이 LOGIN_FAILED")
        void googleMember() {
            Member google = Member.createGoogle(EMAIL, "google-sub", "홍길동", Role.USER);
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.of(google));

            assertThatThrownBy(() -> authService.authenticate(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);

            verify(passwordEncoder, never()).matches(anyString(), anyString()); // null 해시를 비교하지 않음
        }

        @Test
        @DisplayName("비밀번호가 틀리면 LOGIN_FAILED")
        void wrongPassword() {
            Member member = Member.createLocal(EMAIL, HASHED_PASSWORD, "홍길동", null);
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.of(member));
            given(passwordEncoder.matches(RAW_PASSWORD, HASHED_PASSWORD)).willReturn(false);

            assertThatThrownBy(() -> authService.authenticate(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        }
    }

    @Nested
    @DisplayName("로그인(토큰 발급)")
    class JwtLogin {

        private final LoginRequest request = new LoginRequest(EMAIL, RAW_PASSWORD);

        @Test
        @DisplayName("성공: 회원의 실제 권한으로 Access Token을, 같은 회원으로 Refresh Token을 발급한다")
        void success() {
            Member admin = Member.createLocal(EMAIL, HASHED_PASSWORD, "관리자", null);
            ReflectionTestUtils.setField(admin, "id", 9L);
            ReflectionTestUtils.setField(admin, "role", Role.ADMIN); // 관리자도 USER로 고정되지 않는지 확인
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.of(admin));
            given(passwordEncoder.matches(RAW_PASSWORD, HASHED_PASSWORD)).willReturn(true);
            given(jwtProvider.createAccessToken(9L, Role.ADMIN)).willReturn("access-token");
            given(jwtProvider.getExpiresInSeconds()).willReturn(1800L);
            given(refreshTokenService.issue(admin)).willReturn("raw-refresh-token");

            LoginResult result = authService.jwtLogin(request);

            assertThat(result.response().accessToken()).isEqualTo("access-token");
            assertThat(result.response().expiresIn()).isEqualTo(1800L);
            assertThat(result.refreshToken()).isEqualTo("raw-refresh-token"); // 쿠키로 나갈 원문
        }

        @Test
        @DisplayName("비밀번호가 틀리면 LOGIN_FAILED, 토큰을 만들지 않는다")
        void wrongPassword() {
            Member member = Member.createLocal(EMAIL, HASHED_PASSWORD, "홍길동", null);
            given(memberRepository.findByEmail(EMAIL)).willReturn(Optional.of(member));
            given(passwordEncoder.matches(RAW_PASSWORD, HASHED_PASSWORD)).willReturn(false);

            assertThatThrownBy(() -> authService.jwtLogin(request))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);

            verify(jwtProvider, never()).createAccessToken(anyLong(), any());
            verify(refreshTokenService, never()).issue(any()); // 실패하면 Refresh Token도 DB에 만들지 않음
        }
    }
}
