package io.github.gumitrio.backend.common.filter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.gumitrio.backend.common.config.RateLimitProperties;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.ApiResponse;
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
    private final JsonMapper jsonMapper;
    //ip별 패킷을 보관
    private Cache<String, Bucket> buckets;

    //인메모리용 Caffeine 캐시생성
    public RateLimitFilter(RateLimitProperties properties, JsonMapper jsonMapper){
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.buckets = Caffeine.newBuilder()
                //마지막 접근 후 2분후 요청이 없는 경우 IP항목을 비운ㄷ나.
                .expireAfterAccess(properties.period().multipliedBy(2))
                .maximumSize(100_000)
                .build()
                ;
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
        long retryAfter = TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill())+1;
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
        writeTooManyRequest(response);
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

    //너무 많은 요청이 오는 경우때 응답할 429 응답을 직접 쓴다. -> filter라서 dispatcher sevlet전에 실행해서
    private void writeTooManyRequest(HttpServletResponse response) throws IOException {
        ErrorCode code = ErrorCode.TOO_MANY_REQUESTS;
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getWriter(), ApiResponse.fail(code, code.getDescription()));
    }
}
