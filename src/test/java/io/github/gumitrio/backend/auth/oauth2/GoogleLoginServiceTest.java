package io.github.gumitrio.backend.auth.oauth2;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.domain.Role;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * GoogleLoginService 단위 테스트. DB 없이 MemberRepository만 가짜로 두고
 * 구글 사용자 정보에 따라 회원을 찾거나 만들고, 권한을 정하고, 실패시키는 규칙을 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class GoogleLoginServiceTest {

    private static final String SUB = "google-sub-123";
    private static final String EMAIL = "user@gmail.com";
    private static final String ADMIN_EMAIL = "admin@gmail.com";

    @Mock
    MemberRepository memberRepository;

    GoogleLoginService googleLoginService;

    @BeforeEach
    void setUp() {
        // OAuth2Properties는 record라 가짜로 만들지 않고 실제 값으로 생성한다.
        // @InjectMocks는 @Mock만 넣어 주므로 서비스도 직접 만든다.
        OAuth2Properties properties = new OAuth2Properties(
                List.of(ADMIN_EMAIL),
                new OAuth2Properties.OAuth2("http://localhost:3000/oauth2/callback"));
        googleLoginService = new GoogleLoginService(memberRepository, properties);
    }

    @Nested
    @DisplayName("이메일 확인 실패")
    class EmailCheck {

        @Test
        @DisplayName("구글이 이메일 인증을 안 했다고 하면 LOGIN_FAILED, DB는 조회하지 않는다")
        void emailNotVerified() {
            assertThatThrownBy(() -> googleLoginService.login(SUB, EMAIL, false, "홍길동"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);

            verifyNoInteractions(memberRepository);
        }

        @Test
        @DisplayName("이메일이 없으면(null) LOGIN_FAILED")
        void emailNull() {
            assertThatThrownBy(() -> googleLoginService.login(SUB, null, true, "홍길동"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);

            verifyNoInteractions(memberRepository);
        }

        @Test
        @DisplayName("이메일이 공백이면 LOGIN_FAILED")
        void emailBlank() {
            assertThatThrownBy(() -> googleLoginService.login(SUB, "  ", true, "홍길동"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);

            verifyNoInteractions(memberRepository);
        }
    }

    @Nested
    @DisplayName("기존 구글 회원")
    class ExistingMember {

        @Test
        @DisplayName("(GOOGLE, sub)로 찾은 회원을 그대로 돌려주고 새로 저장하지 않는다")
        void returnsExistingMember() {
            Member existing = Member.createGoogle(EMAIL, SUB, "홍길동", Role.USER);
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB))
                    .willReturn(Optional.of(existing));

            Member result = googleLoginService.login(SUB, EMAIL, true, "홍길동");

            assertThat(result).isSameAs(existing);
            assertThat(result.getRole()).isEqualTo(Role.USER);
            verify(memberRepository, never()).existsByEmail(anyString());
            verify(memberRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("관리자 목록에 추가된 회원은 다음 로그인 때 ADMIN으로 바뀐다")
        void promotedToAdmin() {
            Member existing = Member.createGoogle(ADMIN_EMAIL, SUB, "관리자", Role.USER);
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB))
                    .willReturn(Optional.of(existing));

            Member result = googleLoginService.login(SUB, ADMIN_EMAIL, true, "관리자");

            assertThat(result.getRole()).isEqualTo(Role.ADMIN);
        }

        @Test
        @DisplayName("관리자 목록에서 빠진 회원은 다음 로그인 때 USER로 바뀐다")
        void demotedToUser() {
            Member existing = Member.createGoogle(EMAIL, SUB, "전 관리자", Role.ADMIN);
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB))
                    .willReturn(Optional.of(existing));

            Member result = googleLoginService.login(SUB, EMAIL, true, "전 관리자");

            assertThat(result.getRole()).isEqualTo(Role.USER);
        }

        @Test
        @DisplayName("구글 계정 이메일이 바뀌어도 sub가 같으면 같은 회원으로 로그인된다")
        void sameSubDifferentEmail() {
            Member existing = Member.createGoogle("old@gmail.com", SUB, "홍길동", Role.USER);
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB))
                    .willReturn(Optional.of(existing));

            Member result = googleLoginService.login(SUB, "new@gmail.com", true, "홍길동");

            assertThat(result).isSameAs(existing);
            verify(memberRepository, never()).existsByEmail(anyString()); // 새 이메일로 중복 검사도 하지 않음
            verify(memberRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("새 회원 가입")
    class NewMember {

        @Test
        @DisplayName("처음 로그인하면 GOOGLE 회원으로 저장된다 (비밀번호·주소 없음)")
        void signupAsUser() {
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB)).willReturn(Optional.empty());
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false);
            given(memberRepository.saveAndFlush(any(Member.class))).willAnswer(inv -> inv.getArgument(0));

            Member result = googleLoginService.login(SUB, EMAIL, true, "홍길동");

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).saveAndFlush(captor.capture());
            Member saved = captor.getValue();

            assertThat(result).isSameAs(saved);
            assertThat(saved.getEmail()).isEqualTo(EMAIL);
            assertThat(saved.getProvider()).isEqualTo(Provider.GOOGLE);
            assertThat(saved.getProviderId()).isEqualTo(SUB);
            assertThat(saved.getName()).isEqualTo("홍길동");
            assertThat(saved.getRole()).isEqualTo(Role.USER);
            assertThat(saved.getPassword()).isNull();
            assertThat(saved.getAddress()).isNull();
        }

        @Test
        @DisplayName("관리자 이메일로 처음 로그인하면 ADMIN으로 저장된다 (대소문자 무시)")
        void signupAsAdmin() {
            String upperAdmin = "ADMIN@Gmail.com";
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB)).willReturn(Optional.empty());
            given(memberRepository.existsByEmail(upperAdmin)).willReturn(false);
            given(memberRepository.saveAndFlush(any(Member.class))).willAnswer(inv -> inv.getArgument(0));

            Member result = googleLoginService.login(SUB, upperAdmin, true, "관리자");

            assertThat(result.getRole()).isEqualTo(Role.ADMIN);
        }

        @Test
        @DisplayName("구글 이름이 비어 있으면 이메일을 이름으로 쓴다")
        void blankNameUsesEmail() {
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB)).willReturn(Optional.empty());
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false);
            given(memberRepository.saveAndFlush(any(Member.class))).willAnswer(inv -> inv.getArgument(0));

            Member result = googleLoginService.login(SUB, EMAIL, true, null);

            assertThat(result.getName()).isEqualTo(EMAIL);
        }

        @Test
        @DisplayName("같은 이메일로 이메일 가입한 회원이 있으면 DUPLICATE_EMAIL, 자동으로 합치지 않는다")
        void duplicateEmail() {
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB)).willReturn(Optional.empty());
            given(memberRepository.existsByEmail(EMAIL)).willReturn(true);

            assertThatThrownBy(() -> googleLoginService.login(SUB, EMAIL, true, "홍길동"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);

            verify(memberRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("동시에 가입해 DB 유니크 제약에 걸리면 DUPLICATE_EMAIL로 바꿔 던진다")
        void concurrentSignup() {
            given(memberRepository.findByProviderAndProviderId(Provider.GOOGLE, SUB)).willReturn(Optional.empty());
            given(memberRepository.existsByEmail(EMAIL)).willReturn(false);
            given(memberRepository.saveAndFlush(any(Member.class)))
                    .willThrow(new DataIntegrityViolationException("uk_member_email"));

            assertThatThrownBy(() -> googleLoginService.login(SUB, EMAIL, true, "홍길동"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
        }
    }
}
