package io.github.gumitrio.backend.common.config;

import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginFailureHandler;
import io.github.gumitrio.backend.auth.oauth2.OAuth2LoginSuccessHandler;
import io.github.gumitrio.backend.common.filter.RateLimitFilter;
import io.github.gumitrio.backend.common.security.ErrorResponseWriter;
import io.github.gumitrio.backend.common.security.JwtAccessDeniedHandler;
import io.github.gumitrio.backend.common.security.JwtAuthenticationEntryPoint;
import io.github.gumitrio.backend.common.security.TestMemberIdFilter;
import io.github.gumitrio.backend.common.security.jwt.JwtAuthenticationFilter;
import io.github.gumitrio.backend.common.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(RateLimitProperties.class)
@RequiredArgsConstructor
public class SecurityConfig {

    private final Environment environment; // local 실험용 환경 구분
    private final JwtProvider jwtProvider; // JWT 인증 필터에 넘겨줄 토큰 검증기
    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler; // 구글 로그인 성공: 회원 조회·가입 → Refresh Token 쿠키 → 리다이렉트
    private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler; // 구글 로그인 실패: ?error=LOGIN_FAILED로 리다이렉트
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;

    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, RateLimitProperties rateLimitProperties,
                                                   ErrorResponseWriter errorResponseWriter) throws Exception{
        http
                .csrf(AbstractHttpConfigurer::disable) // 향후 JWT 기반 개발을 하기에 Spring Security이 세션 기반에 적용하는 CSRF 토큰 검증을 비활성화, 서버에서 사용자 정보를 세션에 저장하지 않는 Stateless를 유지하기 위해
                .formLogin(AbstractHttpConfigurer::disable) // 스프링 기본 제공 HTML 로그인 페이지 비활성화, Front나 JSON을 통해 요청을 보내도록
                .httpBasic(AbstractHttpConfigurer::disable) // httpBasic : 헤더에 Id/Password를 단순 인코딩(Base64)해서 실어 보내는 구식 인증 방식 해제
                .logout(AbstractHttpConfigurer::disable) // Spring Security의 기본 로그아웃은 세션을 무효화 & 쿠키 삭제 → JWT를 쓸거기에 세션에 저장하지 않아서 무의미, 비활성화
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                ) // JWT로 인해 사용자의 상태를 Session에 저장하지 않음
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll() // TODO: 임시 설정, 모두 허가, 통합(12/8~9) 때 권한 교체 예정
                )
                // 구글 로그인: 시작 GET /oauth2/authorization/google, 콜백 GET /login/oauth2/code/google (Spring 기본 경로)
                // 성공·실패 후 처리는 직접 만든 핸들러가 맡음 (기본 동작인 세션 로그인·기본 페이지 이동 대신 쿠키 발급·리다이렉트)
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(oAuth2LoginSuccessHandler)
                        .failureHandler(oAuth2LoginFailureHandler)
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint) // 401
                        .accessDeniedHandler(jwtAccessDeniedHandler) // 403
                );

        // Authorization: Bearer 토큰을 검증해 SecurityContext에 회원 ID 권한을 넣음 (모든 프로필에서 사용)
        http.addFilterBefore(new JwtAuthenticationFilter(jwtProvider),
                            UsernamePasswordAuthenticationFilter.class);

        // ip별 요청 수 제한 추가
        http
                .addFilterBefore(new RateLimitFilter(rateLimitProperties, errorResponseWriter),
                AuthorizationFilter.class);

        // TODO: 통합(12/8~9) 때 삭제
        if(environment.matchesProfiles("local")){
            http.addFilterBefore(new TestMemberIdFilter(),
                                UsernamePasswordAuthenticationFilter.class);
        } // 실험용 로컬 환경일때만 임시적으로 테스트용 인증 필터를 기본 로그인 필터보다 먼저 실행되도록 체인에 끼워넣음

        return http.build();
    }
}
