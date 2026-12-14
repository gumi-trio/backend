package io.github.gumitrio.backend.common.filter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.gumitrio.backend.common.config.RateLimitProperties;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.ApiResponse;
import io.github.gumitrio.backend.common.security.ErrorResponseWriter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

//OncePerRequestFilter로 한 요청에 한번만 실행되도록 보장
public class RateLimitFilter extends OncePerRequestFilter {

    //application.yaml에서 설정한 값 불러온다
    private final RateLimitProperties properties;
    //응답 본문을 json으로 변환
    private final ErrorResponseWriter errorResponseWriter;
    //ip별 패킷을 보관
    private Cache<String, Bucket> buckets;
    //Rate Limiting에 걸린 요청 개수
    private final Counter blockedCounter;

    //인메모리용 Caffeine 캐시생성
    public RateLimitFilter(RateLimitProperties properties, ErrorResponseWriter errorResponseWriter, MeterRegistry meterRegistry) {
        this.properties = properties;
        this.errorResponseWriter = errorResponseWriter;
        this.buckets = Caffeine.newBuilder()
                //마지막 접근 후 2분후 요청이 없는 경우 IP항목을 비운다.
                .expireAfterAccess(properties.period().multipliedBy(2))
                .maximumSize(100_000)
                .build()
                ;
        //생성자 떄 미리 등록해놓아 그래프가 no data가 되는것을 방지한다.
        this.blockedCounter = Counter.builder("rate.limit.blocked")
                .description("요청 한도 초과로 차단한 요청 수")
                .register(meterRegistry);
    }

    @Override
    //건너뛸 요청 선택
    protected  boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        // yaml에서 false 선택하거나 /actuator 경로로 Prometheus가 지표를 수집하는 경우에는 모니터링을 끊는다.
        return !properties.enabled()
        || request.getRequestURI().startsWith("/actuator");
    }

    @Override
    //필터 핵심로직
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        //상대방 ip 주소를 저장
        String ip = request.getRemoteAddr();
        //bucket이 이미 있는경우 꺼낸다.
        Bucket bucket = buckets.get(ip, key -> newBucket());
        //
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

        // 통과하는 경우
        if(probe.isConsumed()){
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            filterChain.doFilter(request, response);
            return;
        }

        //막는 경우
        blockedCounter.increment();

        long retryAfter = TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill())+1;
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
        errorResponseWriter.write(response, ErrorCode.TOO_MANY_REQUESTS);
    }

    //버킷 생성 규칙
    private Bucket newBucket(){
        return Bucket.builder()
                .addLimit(limit -> limit
                        .capacity(properties.capacity())
                        .refillIntervally(properties.capacity(),
                        properties.period()))
                        .build()
                ;
    }


}
