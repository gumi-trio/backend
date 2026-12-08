package io.github.gumitrio.backend.common.security;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

import static io.github.gumitrio.backend.common.security.jwt.JwtAuthenticationFilter.JWT_ERROR_ATTRIBUTE;

/**
 * 인증이 필요한 API에 인증 없이 접근했을 때 호출됨.
 * oauth2Login 기본값(구글 로그인 페이지로 302)은 프런트의 API 호출이 처리할 수 없으므로 401 JSON으로 대신 응답하고,
 * JwtAuthenticationFilter가 남긴 실패 이유(만료/위조)에 따라 TOKEN_EXPIRED 또는 INVALID_TOKEN을 고른다.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ErrorResponseWriter errorResponseWriter;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object error = request.getAttribute(JWT_ERROR_ATTRIBUTE);
        ErrorCode code = (error instanceof ErrorCode c) ? c : ErrorCode.INVALID_TOKEN; // ErrorCode면 그대로, 아니면(토큰 미전송) INVALID_TOKEN
        errorResponseWriter.write(response, code);
    }
}
