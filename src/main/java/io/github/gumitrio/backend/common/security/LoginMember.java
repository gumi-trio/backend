package io.github.gumitrio.backend.common.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.PARAMETER) // 애노테이션이 메서드의 파라미터에만 붙일 수 있게 제한
@Retention(RetentionPolicy.RUNTIME) // 실행 중에도 애노테이션을 찾을 수 있게 함
public @interface LoginMember {
}
