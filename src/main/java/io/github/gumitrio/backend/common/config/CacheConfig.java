package io.github.gumitrio.backend.common.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.gumitrio.backend.common.constants.CacheNames;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {
    private static final Duration TTL = Duration.ofMinutes(10);

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false); //registerCustomCache보다 먼저 호출을 해야지 적용이 된다.

        //시작할 때 미리 만들어 둬야지 micrometer가 캐시 지표를 연결한다.
        manager.registerCustomCache(CacheNames.ITEM,
                Caffeine.newBuilder()
                        .expireAfterWrite(TTL)
                        .maximumSize(10_000)
                        .recordStats()
                        .build()
                );

        manager.registerCustomCache(CacheNames.ITEMS,
                Caffeine.newBuilder()
                        .expireAfterWrite(TTL)
                        .maximumSize(500)
                        .recordStats()
                        .build()
        );

        // put/evict를 트랜잭션 커밋 이후로 미룬다.
        return new TransactionAwareCacheManagerProxy(manager);
    }
}
