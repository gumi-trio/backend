package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.auth.service.AuthService;
import io.github.gumitrio.backend.auth.service.LoginResult;
import io.github.gumitrio.backend.auth.support.RefreshTokenCookieFactory;
import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginFailureHandler;
import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginSuccessHandler;
import io.github.gumitrio.backend.common.config.SecurityConfig;
import io.github.gumitrio.backend.common.security.ErrorResponseWriter;
import io.github.gumitrio.backend.common.security.JwtAccessDeniedHandler;
import io.github.gumitrio.backend.common.security.JwtAuthenticationEntryPoint;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.common.security.jwt.JwtProperties;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AuthController 웹 계층 테스트. 컨트롤러·검증·예외 처리(GlobalExceptionHandler)만 띄우고
 * AuthService는 가짜(MockitoBean)로 둔다. DB가 필요 없다.
 */
@WebMvcTest(AuthController.class) // 웹 계층(컨트롤러, ControllerAdvice, MVC 설정)만 띄움
@Import({SecurityConfig.class,              // @WebMvcTest는 우리 SecurityConfig를 스캔하지 않으므로 직접 등록 (없으면 기본 보안이 POST를 막음)
        ErrorResponseWriter.class,          // SecurityConfig의 Rate Limit 필터가 쓰는 오류 응답 작성기 (@WebMvcTest는 스캔하지 않음)
        RefreshTokenCookieFactory.class,    // 진짜 쿠키 팩토리를 써서 Set-Cookie 속성까지 확인
        JwtAuthenticationEntryPoint.class,  // SecurityConfig의 401·403 응답 설정에 필요 (@WebMvcTest는 @Component를 스캔하지 않음)
        JwtAccessDeniedHandler.class})
@EnableConfigurationProperties(JwtProperties.class) // 쿠키 팩토리가 쓰는 설정값(14일). @WebMvcTest는 설정값 빈을 스캔하지 않으므로 직접 켬
class AuthControllerTest {

    private static final String SIGNUP_URL = "/api/auth/signup";
    private static final String LOGIN_URL = "/api/auth/login";
    private static final String REFRESH_URL = "/api/auth/refresh";
    private static final String LOGOUT_URL = "/api/auth/logout";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AuthService authService; // 컨트롤러가 주입받을 서비스를 가짜로 교체

    @MockitoBean
    JwtProvider jwtProvider; // SecurityConfig가 JWT 필터를 만들 때 필요. @WebMvcTest는 이 빈을 띄우지 않으므로 가짜로 넣음 (이 테스트는 토큰을 쓰지 않음)

    @MockitoBean
    OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler; // SecurityConfig의 구글 로그인 설정에 필요 (이 테스트는 구글 로그인을 쓰지 않음)

    @MockitoBean
    OAuth2LoginFailureHandler oAuth2LoginFailureHandler;

    @Test
    @DisplayName("회원가입 성공: 201과 회원 ID")
    void signupSuccess() throws Exception {
        given(authService.signup(any(SignupRequest.class))).willReturn(new SignupResponse(1L));

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"password1234","name":"홍길동",
                                 "city":"서울","street":"테헤란로 1","zipcode":"06234"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value(1));
    }

    @Test
    @DisplayName("주소를 생략해도 가입된다: 201")
    void signupWithoutAddress() throws Exception {
        given(authService.signup(any(SignupRequest.class))).willReturn(new SignupResponse(2L));

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"password1234","name":"홍길동"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value(2));
    }

    @Test
    @DisplayName("이메일 중복: 409 DUPLICATE_EMAIL")
    void signupDuplicateEmail() throws Exception {
        given(authService.signup(any(SignupRequest.class)))
                .willThrow(new BusinessException(ErrorCode.DUPLICATE_EMAIL));

        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"password1234","name":"홍길동"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("이메일 형식 오류: 400 INVALID_INPUT, 서비스는 호출되지 않는다")
    void signupInvalidEmail() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-email","password":"password1234","name":"홍길동"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verify(authService, never()).signup(any());
    }

    @Test
    @DisplayName("비밀번호 8자 미만: 400 INVALID_INPUT")
    void signupShortPassword() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"short","name":"홍길동"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("주소 일부만 보내면: 400 INVALID_INPUT")
    void signupPartialAddress() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"password1234","name":"홍길동","city":"서울"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verify(authService, never()).signup(any());
    }

    @Test
    @DisplayName("JSON 형식이 깨지면: 400 INVALID_INPUT")
    void signupBrokenJson() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("로그인 성공: 200, 본문에 accessToken·expiresIn, 쿠키에 Refresh Token (본문에는 Refresh Token 없음)")
    void loginSuccess() throws Exception {
        given(authService.jwtLogin(any(LoginRequest.class)))
                .willReturn(new LoginResult(new LoginResponse("access-token", 1800L), "raw-refresh-token"));

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"password1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.refreshToken").doesNotExist()) // 자바스크립트가 읽는 본문에는 넣지 않음
                .andExpect(header().string("Set-Cookie", allOf(          // 명세의 쿠키 속성 그대로
                        containsString("refresh_token=raw-refresh-token"),
                        containsString("Path=/api/auth"),
                        containsString("Max-Age=1209600"),               // 14일
                        containsString("Secure"),
                        containsString("HttpOnly"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    @DisplayName("로그인 실패: 401 LOGIN_FAILED")
    void loginFailed() throws Exception {
        given(authService.jwtLogin(any(LoginRequest.class)))
                .willThrow(new BusinessException(ErrorCode.LOGIN_FAILED));

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    @DisplayName("로그인 비밀번호가 비어 있으면: 400 INVALID_INPUT, 서비스는 호출되지 않는다")
    void loginBlankPassword() throws Exception {
        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verify(authService, never()).jwtLogin(any());
    }

    @Test
    @DisplayName("재발급 성공: 쿠키 값을 서비스에 넘기고, 새 Access Token은 본문으로, 새 Refresh Token은 쿠키로")
    void refreshSuccess() throws Exception {
        given(authService.refresh("old-refresh-token"))
                .willReturn(new LoginResult(new LoginResponse("new-access-token", 1800L), "new-refresh-token"));

        mockMvc.perform(post(REFRESH_URL)
                        .cookie(new Cookie("refresh_token", "old-refresh-token"))) // 요청 본문 없이 쿠키만
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("refresh_token=new-refresh-token"),
                        containsString("Path=/api/auth"),
                        containsString("HttpOnly"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    @DisplayName("쿠키 없이 재발급: 스프링 기본 400이 아니라 서비스가 판단한 401 INVALID_REFRESH_TOKEN")
    void refreshWithoutCookie() throws Exception {
        given(authService.refresh(null)) // required = false라 쿠키가 없으면 null이 넘어옴
                .willThrow(new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        mockMvc.perform(post(REFRESH_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @DisplayName("재사용된 토큰: 401 REFRESH_TOKEN_REUSED, 새 쿠키를 주지 않는다")
    void refreshReused() throws Exception {
        given(authService.refresh("reused-token"))
                .willThrow(new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED));

        mockMvc.perform(post(REFRESH_URL)
                        .cookie(new Cookie("refresh_token", "reused-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    @DisplayName("로그아웃: 쿠키 값을 서비스에 넘기고 204, Max-Age=0 쿠키로 브라우저 쿠키를 지운다")
    void logout() throws Exception {
        mockMvc.perform(post(LOGOUT_URL)
                        .cookie(new Cookie("refresh_token", "raw-refresh-token")))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("refresh_token="),
                        containsString("Path=/api/auth"),   // 발급 때와 경로가 같아야 브라우저가 같은 쿠키로 보고 지움
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"))));

        verify(authService).logout("raw-refresh-token");
    }

    @Test
    @DisplayName("쿠키 없이 로그아웃해도 400·401이 아니라 204 (서비스에는 null이 넘어감)")
    void logoutWithoutCookie() throws Exception {
        mockMvc.perform(post(LOGOUT_URL))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        verify(authService).logout(null);
    }
}
