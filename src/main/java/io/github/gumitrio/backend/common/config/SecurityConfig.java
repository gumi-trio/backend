package io.github.gumitrio.backend.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception{
        http
                .csrf(AbstractHttpConfigurer::disable) // 향후 JWT 기반 개발을 하기에 Spring Security이 세션 기반에 적용하는 CSRF 토큰 검증을 비활성화, 서버에서 사용자 정보를 세션에 저장하지 않는 Stateless를 유지하기 위해
                .formLogin(AbstractHttpConfigurer::disable) // 스프링 기본 제공 HTML 로그인 페이지 비활성화, Front나 JSON을 통해 요청을 보내도록
                .httpBasic(AbstractHttpConfigurer::disable) // httpBasic : 헤더에 Id/Password를 단순 인코딩(Base64)해서 실어 보내는 구식 인증 방식 해제
                .logout(AbstractHttpConfigurer::disable) // Spring Security의 기본 로그아웃은 세션을 무효화 & 쿠키 삭제 → JWT를 쓸거기에 세션에 저장하지 않아서 무의미, 비활성화
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                ) // JWT로 인해 사용자의 상태를 Session에 저장하지 않음
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll() // 임시 설정, 모두 허가
                );

        return http.build();
    }
}
