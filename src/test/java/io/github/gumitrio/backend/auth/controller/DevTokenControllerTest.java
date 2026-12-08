package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginFailureHandler;
import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginSuccessHandler;
import io.github.gumitrio.backend.common.config.SecurityConfig;
import io.github.gumitrio.backend.common.security.ErrorResponseWriter;
import io.github.gumitrio.backend.common.security.JwtAccessDeniedHandler;
import io.github.gumitrio.backend.common.security.JwtAuthenticationEntryPoint;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.domain.Role;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/dev/token 웹 계층 테스트 (local 프로필).
 * 기본 프로필이 local(application.yaml의 spring.profiles.default)이라 DevTokenController가 등록된다.
 */
@WebMvcTest(DevTokenController.class)
@Import({SecurityConfig.class, ErrorResponseWriter.class, // ErrorResponseWriter: SecurityConfig의 Rate Limit 필터가 쓰는 오류 응답 작성기 (@WebMvcTest는 스캔하지 않음)
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class}) // SecurityConfig의 401·403 응답 설정에 필요
class DevTokenControllerTest {

    private static final String URL = "/api/dev/token";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MemberRepository memberRepository; // 회원 존재 여부만 가짜로 정함

    @MockitoBean
    JwtProvider jwtProvider; // 토큰 발급 결과를 가짜로 정함 (SecurityConfig의 JWT 필터에도 필요)

    @MockitoBean
    OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler; // SecurityConfig의 구글 로그인 설정에 필요 (이 테스트는 구글 로그인을 쓰지 않음)

    @MockitoBean
    OAuth2LoginFailureHandler oAuth2LoginFailureHandler;

    @Test
    @DisplayName("있는 회원이면 요청한 권한으로 토큰을 발급한다: 200")
    void issueToken() throws Exception {
        given(memberRepository.existsById(1L)).willReturn(true);
        given(jwtProvider.createAccessToken(1L, Role.ADMIN)).willReturn("admin-token");

        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":1,"role":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("admin-token"));
    }

    @Test
    @DisplayName("없는 회원이면 404 MEMBER_NOT_FOUND, 토큰을 만들지 않는다")
    void memberNotFound() throws Exception {
        given(memberRepository.existsById(999L)).willReturn(false);

        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":999,"role":"USER"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));

        verify(jwtProvider, never()).createAccessToken(anyLong(), any());
    }

    @Test
    @DisplayName("없는 권한(MANAGER)이면 400 INVALID_INPUT")
    void invalidRole() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":1,"role":"MANAGER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("memberId가 없으면 400 INVALID_INPUT")
    void missingMemberId() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"USER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }
}
