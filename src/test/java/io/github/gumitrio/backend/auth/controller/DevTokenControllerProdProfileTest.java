package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginFailureHandler;
import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginSuccessHandler;
import io.github.gumitrio.backend.common.config.SecurityConfig;
import io.github.gumitrio.backend.common.security.ErrorResponseWriter;
import io.github.gumitrio.backend.common.security.JwtAccessDeniedHandler;
import io.github.gumitrio.backend.common.security.JwtAuthenticationEntryPoint;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 운영(prod) 프로필에서는 @Profile("local")인 DevTokenController가 만들어지지 않아 경로 자체가 없어야 한다.
 */
@WebMvcTest(DevTokenController.class)
@Import({SecurityConfig.class, ErrorResponseWriter.class, // ErrorResponseWriter: SecurityConfig의 Rate Limit 필터가 쓰는 오류 응답 작성기 (@WebMvcTest는 스캔하지 않음)
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class}) // SecurityConfig의 401·403 응답 설정에 필요
@ActiveProfiles("prod")
class DevTokenControllerProdProfileTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ApplicationContext context;

    @MockitoBean
    MemberRepository memberRepository;

    @MockitoBean
    JwtProvider jwtProvider;

    @MockitoBean
    OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler; // SecurityConfig의 구글 로그인 설정에 필요 (이 테스트는 구글 로그인을 쓰지 않음)

    @MockitoBean
    OAuth2LoginFailureHandler oAuth2LoginFailureHandler;

    @Test
    @DisplayName("prod 프로필에서는 DevTokenController 빈이 없고 /api/dev/token은 404")
    void notAvailableInProd() throws Exception {
        assertThat(context.getBeansOfType(DevTokenController.class)).isEmpty();

        mockMvc.perform(post("/api/dev/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":1,"role":"ADMIN"}
                                """))
                .andExpect(status().isNotFound());
    }
}
