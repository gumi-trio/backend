package io.github.gumitrio.backend.auth.oauth2;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated // 바인딩된 설정값에 @NotBlank, @NotNull, @Min 같은 검증 애노테이션을 적용
@ConfigurationProperties(prefix = "app") // 외부 설정 파일에서 app.*로 시작하는 속성들을 클래스 필드에 자동으로 바인딩
public record OAuth2Properties(
   List<String> adminEmails,
   @Valid OAuth2 oauth2
) {
    public record OAuth2(@NotBlank String redirectUri) {}

    public boolean isAdmin(String email) {
        if (email == null || adminEmails == null) {
            return false;
        }
        String target = email.trim();
        for (String adminEmail : adminEmails) {
            if (target.equalsIgnoreCase(adminEmail.trim())) { // 대소문자 구분 없이 두 문자열이 같은지 비교
                return true;
            }
        }
        return false;
    }
}
