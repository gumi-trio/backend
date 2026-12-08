package io.github.gumitrio.backend.common.security;

import io.github.gumitrio.backend.common.security.jwt.JwtProperties;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import io.github.gumitrio.backend.member.domain.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Base64;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 인증·인가 실패 응답(401·403)을 실제 SecurityConfig 필터 체인으로 검증한다.
 * JWT 필터가 남긴 실패 이유(만료/위조) → JwtAuthenticationEntryPoint(401) / JwtAccessDeniedHandler(403).
 *
 * 지금 SecurityConfig는 anyRequest().permitAll()이라 URL 규칙으로 막히는 API가 없다.
 * 그래서 테스트 컨트롤러가 관리자가 아니면 AccessDeniedException을 직접 던진다.
 * URL 규칙(AuthorizationFilter)이 막을 때 던지는 예외와 같은 종류라,
 * ExceptionTranslationFilter가 똑같이 받아 비회원이면 EntryPoint(401), 회원이면 AccessDeniedHandler(403)로 보낸다.
 * TODO: 통합(URL별 권한 지정) 후에는 실제 보호 경로로 바꿔도 된다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthExceptionHandlingTest.TestController.class)
class AuthExceptionHandlingTest {

    private static final String ADMIN_URL = "/test/auth-exception/admin";
    private static final String PUBLIC_URL = "/test/auth-exception/public";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtProvider jwtProvider; // application-local.yaml의 비밀키로 정상 토큰 발급

    @Autowired
    JwtProperties jwtProperties;

    @RestController
    static class TestController {

        @GetMapping(ADMIN_URL)
        String admin() {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                    .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
            if (!isAdmin) {
                throw new AccessDeniedException("관리자만 접근할 수 있습니다."); // hasRole("ADMIN") 규칙이 막을 때와 같은 예외
            }
            return "ok";
        }

        @GetMapping(PUBLIC_URL)
        String open() {
            return "ok";
        }
    }

    // 같은 비밀키, 만료 시간만 -1분 → 발급 순간 이미 만료된 토큰
    private String expiredToken() {
        JwtProperties expired = new JwtProperties(jwtProperties.secret(), Duration.ofMinutes(-1), jwtProperties.refreshTokenExpiration());
        return new JwtProvider(expired).createAccessToken(1L, Role.ADMIN);
    }

    // 다른 비밀키로 서명 → 서명 검증 실패(위조)
    private String forgedToken() {
        String otherSecret = Base64.getEncoder().encodeToString(new byte[32]);
        JwtProperties other = new JwtProperties(otherSecret, jwtProperties.accessTokenExpiration(), jwtProperties.refreshTokenExpiration());
        return new JwtProvider(other).createAccessToken(1L, Role.ADMIN);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @DisplayName("토큰 없이 보호된 API: 구글 로그인 페이지(302)가 아니라 401 INVALID_TOKEN JSON")
    void noToken() throws Exception {
        mockMvc.perform(get(ADMIN_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location")) // 리다이렉트하지 않음
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("만료된 토큰: 401 TOKEN_EXPIRED (프런트가 재발급을 시도할 수 있게 위조와 구분)")
    void expired() throws Exception {
        mockMvc.perform(get(ADMIN_URL).header("Authorization", bearer(expiredToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    @DisplayName("다른 키로 서명된(위조) 토큰: 401 INVALID_TOKEN")
    void forged() throws Exception {
        mockMvc.perform(get(ADMIN_URL).header("Authorization", bearer(forgedToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("형식이 깨진 토큰: 500이 아니라 401 INVALID_TOKEN")
    void malformed() throws Exception {
        mockMvc.perform(get(ADMIN_URL).header("Authorization", bearer("not-a-jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("로그인했지만 권한 부족(USER → 관리자 API): 403 ACCESS_DENIED")
    void userOnAdminApi() throws Exception {
        String userToken = jwtProvider.createAccessToken(1L, Role.USER);

        mockMvc.perform(get(ADMIN_URL).header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("관리자 토큰: 200")
    void adminOnAdminApi() throws Exception {
        String adminToken = jwtProvider.createAccessToken(1L, Role.ADMIN);

        mockMvc.perform(get(ADMIN_URL).header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @Test
    @DisplayName("공개 API는 만료 토큰이 붙어 와도 200 (필터는 이유만 남기고 막지 않음)")
    void expiredTokenOnPublicApi() throws Exception {
        mockMvc.perform(get(PUBLIC_URL).header("Authorization", bearer(expiredToken())))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @Test
    @DisplayName("EntryPoint를 바꿔도 구글 로그인 시작 주소는 그대로 구글로 리다이렉트")
    void googleLoginStillRedirects() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("accounts.google.com")));
    }
}
