package io.github.gumitrio.backend.member.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.domain.Role;
import io.github.gumitrio.backend.member.dto.AddressUpdateRequest;
import io.github.gumitrio.backend.member.dto.MemberResponse;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

/**
 * MemberService 단위 테스트. DB 없이 MemberRepository를 가짜(Mock)로 두고 조회·주소 변경 규칙만 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final Long MEMBER_ID = 7L;

    @Mock
    MemberRepository memberRepository;

    @InjectMocks
    MemberService memberService;

    private Member localMember(Address address) {
        Member member = Member.createLocal("user@example.com", "$2a$10$hashed", "홍길동", address);
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        return member;
    }

    @Test
    @DisplayName("내 정보 조회: 회원 정보와 주소를 응답 DTO로 돌려준다")
    void getMe() {
        given(memberRepository.findById(MEMBER_ID))
                .willReturn(Optional.of(localMember(new Address("서울", "테헤란로 1", "06234"))));

        MemberResponse response = memberService.getMe(MEMBER_ID);

        assertThat(response.memberId()).isEqualTo(MEMBER_ID);
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.name()).isEqualTo("홍길동");
        assertThat(response.provider()).isEqualTo(Provider.LOCAL);
        assertThat(response.role()).isEqualTo(Role.USER);
        assertThat(response.address().city()).isEqualTo("서울");
        assertThat(response.address().street()).isEqualTo("테헤란로 1");
        assertThat(response.address().zipcode()).isEqualTo("06234");
    }

    @Test
    @DisplayName("주소가 없는 회원(구글 가입 등)은 address가 null이고 예외가 나지 않는다")
    void getMeWithoutAddress() {
        Member googleMember = Member.createGoogle("google@example.com", "google-sub", "구글회원", Role.USER);
        ReflectionTestUtils.setField(googleMember, "id", MEMBER_ID);
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(googleMember));

        MemberResponse response = memberService.getMe(MEMBER_ID);

        assertThat(response.provider()).isEqualTo(Provider.GOOGLE);
        assertThat(response.address()).isNull();
    }

    @Test
    @DisplayName("없는 회원 ID로 조회하면 MEMBER_NOT_FOUND")
    void getMeNotFound() {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.getMe(MEMBER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("주소 수정: 조회한 회원의 주소가 요청 값으로 바뀐다 (save 없이 변경 감지로 저장)")
    void updateAddress() {
        Member member = localMember(null); // 주소 없이 가입한 회원
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member));

        memberService.updateAddress(MEMBER_ID, new AddressUpdateRequest("부산", "해운대로 2", "48094"));

        assertThat(member.getAddress().getCity()).isEqualTo("부산");
        assertThat(member.getAddress().getStreet()).isEqualTo("해운대로 2");
        assertThat(member.getAddress().getZipcode()).isEqualTo("48094");
    }

    @Test
    @DisplayName("없는 회원 ID로 주소를 수정하면 MEMBER_NOT_FOUND")
    void updateAddressNotFound() {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.updateAddress(MEMBER_ID, new AddressUpdateRequest("부산", "해운대로 2", "48094")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }
}
