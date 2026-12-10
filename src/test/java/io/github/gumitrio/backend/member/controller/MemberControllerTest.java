package io.github.gumitrio.backend.member.controller;

import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET/PATCH /api/members/me를 실제 DB와 필터 체인으로 검증한다.
 * 로그인은 임시 헤더(X-Test-Member-Id → TestMemberIdFilter → @LoginMember)로 한다.
 * TODO: 통합(TestMemberIdFilter 삭제) 때 Authorization: Bearer 토큰으로 바꾼다.
 *
 * 테스트에 @Transactional을 붙이지 않는다: 붙이면 PATCH의 변경이 커밋되지 않아
 * "실제로 DB에 UPDATE되는지(변경 감지)"를 확인할 수 없다. 대신 만든 회원은 @AfterEach에서 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberControllerTest {

    private static final String URL = "/api/members/me";
    private static final String HEADER = "X-Test-Member-Id";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    private final List<Member> createdMembers = new ArrayList<>();

    @AfterEach
    void tearDown() {
        memberRepository.deleteAll(createdMembers);
    }

    private Member saveMember(Address address) {
        Member member = memberRepository.save(
                Member.createLocal("me" + System.nanoTime() + "@test.com", "$2a$10$hashed", "홍길동", address));
        createdMembers.add(member);
        return member;
    }

    @Test
    @DisplayName("GET: 로그인한 회원의 정보를 200으로 돌려주고, 비밀번호 해시는 응답에 없다")
    void getMe() throws Exception {
        Member member = saveMember(new Address("서울", "테헤란로 1", "06234"));

        mockMvc.perform(get(URL).header(HEADER, member.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(member.getId()))
                .andExpect(jsonPath("$.email").value(member.getEmail()))
                .andExpect(jsonPath("$.name").value("홍길동"))
                .andExpect(jsonPath("$.provider").value("LOCAL"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.address.city").value("서울"))
                .andExpect(jsonPath("$.address.street").value("테헤란로 1"))
                .andExpect(jsonPath("$.address.zipcode").value("06234"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("GET: 주소가 없는 회원은 address가 null")
    void getMeWithoutAddress() throws Exception {
        Member member = saveMember(null);

        mockMvc.perform(get(URL).header(HEADER, member.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").isEmpty());
    }

    @Test
    @DisplayName("GET: 로그인하지 않으면 401 INVALID_TOKEN")
    void getMeWithoutLogin() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("GET: 토큰의 회원이 DB에 없으면 404 MEMBER_NOT_FOUND")
    void getMeNotFound() throws Exception {
        mockMvc.perform(get(URL).header(HEADER, Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
    }

    @Test
    @DisplayName("PATCH: 200 본문 없음, 주소가 DB에 실제로 저장된다")
    void updateAddress() throws Exception {
        Member member = saveMember(null);

        mockMvc.perform(patch(URL).header(HEADER, member.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"city":"부산","street":"해운대로 2","zipcode":"48094"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        Address saved = memberRepository.findById(member.getId()).orElseThrow().getAddress(); // 새 트랜잭션에서 다시 조회
        assertThat(saved.getCity()).isEqualTo("부산");
        assertThat(saved.getStreet()).isEqualTo("해운대로 2");
        assertThat(saved.getZipcode()).isEqualTo("48094");
    }

    @Test
    @DisplayName("PATCH: 필드 하나라도 비면 400 INVALID_INPUT, 기존 주소는 그대로")
    void updateAddressBlankField() throws Exception {
        Member member = saveMember(new Address("서울", "테헤란로 1", "06234"));

        mockMvc.perform(patch(URL).header(HEADER, member.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"city":"부산","street":" ","zipcode":"48094"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        assertThat(memberRepository.findById(member.getId()).orElseThrow().getAddress().getCity()).isEqualTo("서울");
    }

    @Test
    @DisplayName("PATCH: 우편번호가 컬럼 길이(10자)를 넘으면 DB 오류(500) 전에 400 INVALID_INPUT")
    void updateAddressTooLong() throws Exception {
        Member member = saveMember(null);

        mockMvc.perform(patch(URL).header(HEADER, member.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"city":"부산","street":"해운대로 2","zipcode":"12345678901"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("PATCH: 로그인하지 않으면 401 INVALID_TOKEN")
    void updateAddressWithoutLogin() throws Exception {
        mockMvc.perform(patch(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"city":"부산","street":"해운대로 2","zipcode":"48094"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
}
