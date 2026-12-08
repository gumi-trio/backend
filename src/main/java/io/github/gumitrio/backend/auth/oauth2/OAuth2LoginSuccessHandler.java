package io.github.gumitrio.backend.auth.oauth2;

import io.github.gumitrio.backend.auth.service.RefreshTokenService;
import io.github.gumitrio.backend.auth.support.RefreshTokenCookieFactory;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

/**
 * 구글 로그인 성공 처리(HTTP 담당). 회원 조회·가입은 GoogleLoginService(DB 담당)에 맡기고,
 * 여기서는 Refresh Token 쿠키를 내려주고 리다이렉트만 한다.
 * 토큰은 URL에 싣지 않는다: 도착한 페이지가 POST /api/auth/refresh로 Access Token을 받아 간다.
 */
@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final String ADMIN_REDIRECT_PATH = "/swagger-ui/index.html"; // 관리자는 Swagger로 바로 테스트

    private final GoogleLoginService googleLoginService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;
    private final OAuth2Properties oAuth2Properties;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        // scope에 openid가 있어 실제로는 OidcUser가 오지만, 상위 타입 OAuth2User로 받아 속성 이름으로 꺼낸다
        OAuth2User user = (OAuth2User) authentication.getPrincipal();
        String sub = user.getAttribute("sub");                    // 구글 계정 고유 ID (이메일이 바뀌어도 그대로)
        String email = user.getAttribute("email");
        boolean emailVerified = Boolean.TRUE.equals(user.getAttribute("email_verified")); // null이면 false
        String name = user.getAttribute("name");

        String redirectUrl;
        try {
            Member member = googleLoginService.login(sub, email, emailVerified, name);
            String rawRefreshToken = refreshTokenService.issue(member); // DB에는 해시만, 원문은 쿠키로
            response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.create(rawRefreshToken).toString());
            redirectUrl = member.getRole() == Role.ADMIN ? ADMIN_REDIRECT_PATH : oAuth2Properties.oauth2().redirectUri();
        } catch (BusinessException e) {
            // LOGIN_FAILED(이메일 미인증) 또는 DUPLICATE_EMAIL(이메일 가입 회원과 같은 이메일)
            redirectUrl = errorRedirectUrl(e.getErrorCode().name());
        }

        // 구글로 갔다 오는 동안 Spring이 요청 정보(state)를 잠깐 세션에 저장했으므로, 끝나면 세션을 정리한다 (STATELESS 유지)
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        response.sendRedirect(redirectUrl);
    }

    // redirect-uri에 ?error=코드를 붙임. 이미 ?가 있으면 &로 이어 붙여 줌
    private String errorRedirectUrl(String errorCode) {
        return UriComponentsBuilder.fromUriString(oAuth2Properties.oauth2().redirectUri())
                .queryParam("error", errorCode)
                .toUriString();
    }
}
