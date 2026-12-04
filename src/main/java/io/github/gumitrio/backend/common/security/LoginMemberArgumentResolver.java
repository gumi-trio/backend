package io.github.gumitrio.backend.common.security;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

@Component
public class LoginMemberArgumentResolver implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        boolean hasLoginMemberAnnotation = parameter.hasParameterAnnotation(LoginMember.class); // 파라미터에 @LoginMember가 붙어 있는지 확인
        boolean isLong = Long.class.isAssignableFrom(parameter.getParameterType());
        return hasLoginMemberAnnotation && isLong;
    }

    // @LoginMember를 쓰는 API는 모두 로그인이 필요하므로, 회원 ID가 없으면 null을 넘기지 않고 401로 막는다
    @Override
    public Object resolveArgument(MethodParameter parameter,
                                  @Nullable ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest,
                                  @Nullable WebDataBinderFactory binderFactory) {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // 인증 객체가 없거나 principal이 회원 ID(Long)가 아니면(예: 비회원의 "anonymousUser") 401
        if (authentication != null && authentication.getPrincipal() instanceof Long memberId) {
            return memberId;
        }

        throw new BusinessException(ErrorCode.INVALID_TOKEN);
    }
}
