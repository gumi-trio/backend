package io.github.gumitrio.backend.common.security.jwt;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// @Component를 붙이지 않음: 빈이 되면 서블릿 필터로도 자동 등록되어 두 번 실행되므로 SecurityConfig에서 직접 생성해 등록
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer "; // 인증 방식 이름 + 공백 1칸
    public static final String JWT_ERROR_ATTRIBUTE = "jwt_error"; // 인증 실패 이유(ErrorCode)를 EntryPoint에 넘기는 request attribute 이름

    private final JwtProvider jwtProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String headValue = request.getHeader("Authorization"); // Authorization: Bearer abcdefg...

        // Bearer 방식이 아니거나 헤더가 없으면 parse를 호출하지 않고 넘김 (빈 문자열·null은 JwtException이 아니라 IllegalArgumentException이 남)
        if (headValue != null && headValue.startsWith(BEARER_PREFIX)) {
            String token = headValue.substring(BEARER_PREFIX.length());
            if (!token.isBlank()) {
                try {
                    Claims claims = jwtProvider.parse(token);
                    Long memberId = Long.valueOf(claims.getSubject());
                    String role = "ROLE_" + claims.get("role", String.class);

                    // TestMemberIdFilter와 같은 형태(principal = Long 회원 ID)로 넣어 리졸버, 컨트롤러는 그대로 동작
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            memberId,
                            null,
                            List.of(new SimpleGrantedAuthority(role))
                    ); // 인자 3개 생성자: authenticated = true

                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(authentication);
                    SecurityContextHolder.setContext(context);
                } catch (ExpiredJwtException e) {
                    // 만료: 인증 없이 통과시키고 이유만 남김 → 보호된 API면 EntryPoint가 401 TOKEN_EXPIRED로 응답
                    request.setAttribute(JWT_ERROR_ATTRIBUTE, ErrorCode.TOKEN_EXPIRED);
                } catch (JwtException | IllegalArgumentException e) {
                    // 위조, 형식 오류: 위와 같이 통과 → 401 INVALID_TOKEN
                    request.setAttribute(JWT_ERROR_ATTRIBUTE, ErrorCode.INVALID_TOKEN);
                }
            }
        }

        filterChain.doFilter(request, response); // 요청을 다음 필터로 넘김
    }
}
