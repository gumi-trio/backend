package io.github.gumitrio.backend.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

//application.yaml에 넣은 ratelimit 관한 설정값을 의존성 주입을 해주기 위해 사용
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties (
        //RateLimit 유무
        @DefaultValue("true") boolean enabled,
        // 버킷의 최대 토큰수, 허용 가능한 요청의 개수
        @DefaultValue("100") long capacity,
        // 토큰이 다시 채워지는 주기
        @DefaultValue("1m") Duration period
        ){}
