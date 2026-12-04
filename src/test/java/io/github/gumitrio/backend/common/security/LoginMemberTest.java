package io.github.gumitrio.backend.common.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 임시 인증 흐름(X-Test-Member-Id 헤더 → TestMemberIdFilter → SecurityContext → @LoginMember)을 검증한다.
 * 기본 프로필이 local이라 TestMemberIdFilter가 체인에 들어간다.
 */
@SpringBootTest // Tomcat 없이 앱 전체 빈(필터 체인, DispatcherServlet, 리졸버 등)을 띄움
@AutoConfigureMockMvc // 이 애노테이션을 통해 MockMvc를 @Autowired로 사용 가능
@Import(LoginMemberTest.TestController.class) // @SpringBootTest는 앱 전체를 띄우지만, 테스트 클래스 안에 선언된 클래스는 자동 스캔에서 일부러 제외하기에 테스트를 위해 쓰려면 등록해야 됨
class LoginMemberTest {

    private static final String URL = "/test/login-member";
    private static final String HEADER = "X-Test-Member-Id";

    @Autowired
    MockMvc mockMvc; // 서버 없이 필터 체인부터 컨트롤러까지 요청을 보내는 도구

    @RestController
    static class TestController {
        // 필터 체인(TestMemberIdFilter)이 SecurityContext에 저장한 회원 ID를
        // LoginMemberArgumentResolver가 꺼내 넣어 준 memberId를 그대로 응답으로 돌려줌 (회원 ID가 없으면 리졸버가 401을 던져 여기까지 오지 않음)
        @GetMapping(URL)
        Long loginMember(@LoginMember Long memberId) {
            return memberId;
        }
    }

    /*
     * GET /test/login-member HTTP/1.1
     * X-Test-Member-Id: 7
     */
    @Test
    @DisplayName("헤더의 회원 ID가 @LoginMember로 들어온다")
    void headerMemberId() throws Exception {
        mockMvc.perform(get(URL).header(HEADER, "7"))
                .andExpect(status().isOk())
                .andExpect(content().string("7"));
    }

    @Test
    @DisplayName("헤더가 없으면 401 INVALID_TOKEN")
    void noHeader() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("헤더 값이 숫자가 아니면 500 없이 401 INVALID_TOKEN")
    void invalidHeader() throws Exception {
        mockMvc.perform(get(URL).header(HEADER, "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("쿼리 파라미터로는 회원 ID를 넣을 수 없다 (401 INVALID_TOKEN)")
    void queryParamIgnored() throws Exception {
        mockMvc.perform(get(URL).param("memberId", "5"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
}
