package io.github.gumitrio.backend.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// TODO: 통합(12/8~9) 때 삭제
// @Component로 등록하지 않는 이유는 기본 필터 체인에 등록하지 않고, Spring Security에서 필터 체인으로  따로 처리하려고 붙이지 않음
public class TestMemberIdFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Test-Member-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String headValue = request.getHeader(HEADER); // 임시 : 회원 Id, 헤더 받기

        if(headValue != null && !headValue.isBlank()){ // 없거나 빌 경우 dofilter로 넘어감
            try{
                Long memberId = Long.parseLong(headValue.trim());

                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        memberId,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                ); // 실험용 인증 객체 생성, authenticated = true
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }catch (NumberFormatException numberFormatException){
                //숫자가 아니면 인증하지 않고 비회원으로 통과시킴
            }
        }
        filterChain.doFilter(request, response); //요청을 컨트롤러까지 보냄
    }
}
