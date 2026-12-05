package io.github.gumitrio.backend.auth.controller;

import io.github.gumitrio.backend.auth.dto.LoginRequest;
import io.github.gumitrio.backend.auth.dto.LoginResponse;
import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.auth.service.AuthService;
import io.github.gumitrio.backend.auth.service.LoginResult;
import io.github.gumitrio.backend.auth.support.RefreshTokenCookieFactory;
import io.github.gumitrio.backend.common.config.SecurityConfig;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.common.security.jwt.JwtProperties;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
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
@Import({SecurityConfig.class,     // @WebMvcTest는 우리 SecurityConfig를 스캔하지 않으므로 직접 등록 (없으면 기본 보안이 POST를 막음)
        RefreshTokenCookieFactory.class}) // 진짜 쿠키 팩토리를 써서 Set-Cookie 속성까지 확인
@EnableConfigurationProperties(JwtProperties.class) // 쿠키 팩토리가 쓰는 설정값(14일). @WebMvcTest는 설정값 빈을 스캔하지 않으므로 직접 켬
class AuthControllerTest {

    private static final String SIGNUP_URL = "/api/auth/signup";
    private static final String LOGIN_URL = "/api/auth/login";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AuthService authService; // 컨트롤러가 주입받을 서비스를 가짜로 교체

    @MockitoBean
    JwtProvider jwtProvider; // SecurityConfig가 JWT 필터를 만들 때 필요. @WebMvcTest는 이 빈을 띄우지 않으므로 가짜로 넣음 (이 테스트는 토큰을 쓰지 않음)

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
}
