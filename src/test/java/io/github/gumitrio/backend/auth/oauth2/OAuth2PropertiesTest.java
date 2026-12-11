package io.github.gumitrio.backend.auth.oauth2;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * OAuth2Properties.isAdmin 단위 테스트. 환경 변수 APP_ADMIN_EMAILS는 사람이 직접 적으므로
 * 대소문자·앞뒤 공백이 섞여도 같은 이메일로 판단하는지, 설정이 비어도 터지지 않는지 확인한다.
 */
class OAuth2PropertiesTest {

    private static final OAuth2Properties.OAuth2 OAUTH2 =
            new OAuth2Properties.OAuth2("http://localhost:3000/oauth2/callback");

    @Test
    @DisplayName("목록에 있는 이메일이면 true")
    void adminEmail() {
        OAuth2Properties properties = new OAuth2Properties(List.of("admin@gmail.com", "boss@gmail.com"), OAUTH2);

        assertThat(properties.isAdmin("boss@gmail.com")).isTrue();
    }

    @Test
    @DisplayName("목록에 없는 이메일이면 false")
    void notAdminEmail() {
        OAuth2Properties properties = new OAuth2Properties(List.of("admin@gmail.com"), OAUTH2);

        assertThat(properties.isAdmin("user@gmail.com")).isFalse();
    }

    @Test
    @DisplayName("대소문자와 앞뒤 공백은 무시한다 (\"a@x.com, B@x.com\"처럼 적어도 동작)")
    void ignoresCaseAndSpaces() {
        OAuth2Properties properties = new OAuth2Properties(List.of(" Admin@Gmail.com "), OAUTH2);

        assertThat(properties.isAdmin("admin@gmail.com")).isTrue();
        assertThat(properties.isAdmin("  ADMIN@GMAIL.COM")).isTrue();
    }

    @Test
    @DisplayName("관리자 목록 설정이 없거나(null) 이메일이 null이면 false (예외 없음)")
    void nullSafe() {
        OAuth2Properties noAdmins = new OAuth2Properties(null, OAUTH2);
        OAuth2Properties properties = new OAuth2Properties(List.of("admin@gmail.com"), OAUTH2);

        assertThat(noAdmins.isAdmin("admin@gmail.com")).isFalse();
        assertThat(properties.isAdmin(null)).isFalse();
    }

    @Test
    @DisplayName("일부만 같은 이메일은 관리자가 아니다")
    void partialMatchIsNotAdmin() {
        OAuth2Properties properties = new OAuth2Properties(List.of("admin@gmail.com"), OAUTH2);

        assertThat(properties.isAdmin("admin@gmail.com.evil.com")).isFalse();
        assertThat(properties.isAdmin("xadmin@gmail.com")).isFalse();
    }
}
