package io.github.gumitrio.backend.auth.oauth2;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

/**
 * 구글 로그인 실패 처리. 구글 쪽에서 실패한 경우(사용자가 동의 거부, state 불일치, 토큰 교환 실패 등)에 불린다.
 * 우리 서버의 판단으로 실패한 경우(이메일 미인증·이메일 중복)는 성공 핸들러가 ?error=코드로 처리한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final OAuth2Properties oAuth2Properties;

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        // 1. 실패 원인 로깅 (구글 인증 거부, state 불일치, 토큰 교환 실패 등). 사용자에게는 원인을 알리지 않음, 개발자 전용
        if (exception instanceof OAuth2AuthenticationException oauth2Ex) {
            log.warn("OAuth2 로그인 실패 - errorCode: {}, description: {}",
                    oauth2Ex.getError().getErrorCode(),
                    oauth2Ex.getError().getDescription());
        } else {
            log.warn("OAuth2 로그인 실패 - message: {}", exception.getMessage());
        }

        // 2. 성공 핸들러와 동일하게 OAuth2 state 검증용 임시 세션 정리 (이유는 OAuth2LoginSuccessHandler 주석 참고), 나중에 여러 서버 사용시 고쳐야 됨
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        // 3. 명세대로 LOGIN_FAILED로 통일하여 리다이렉트
        response.sendRedirect(errorRedirectUrl(ErrorCode.LOGIN_FAILED.name()));
    }

    // redirect-uri에 ?error=코드를 붙임. 이미 ?가 있으면 &로 이어 붙여 줌
    private String errorRedirectUrl(String errorCode) {
        return UriComponentsBuilder.fromUriString(oAuth2Properties.oauth2().redirectUri())
                .queryParam("error", errorCode)
                .toUriString();
    }
}
