package com.example.hellospring.content;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ContentCacheTest {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final ContentCache cache = new ContentCache(redis, JsonMapper.builder().build());

    @BeforeEach
    void configureRedis() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    void storesOnlyTheDtoAsJsonWithTtlAndReadsItBack() {
        String key = "cms:content:v2:12:revision";
        ContentResponse dto = new ContentResponse(12L, ContentType.ARTICLE, "Title", "Text",
                "Author", Instant.parse("2026-11-28T10:00:00Z"), null, null, null);
        AtomicReference<String> stored = new AtomicReference<>();
        doAnswer(call -> {
            stored.set(call.getArgument(1));
            return null;
        }).when(values).set(eq(key), anyString(), eq(Duration.ofSeconds(60)));
        when(values.get(key)).thenAnswer(call -> stored.get());

        cache.save(dto, "revision");
        assertEquals(dto, cache.get(12, "revision"));
        assertNull(cache.get(12, "other-revision"));
        cache.remove(12, "revision");
        verify(redis).delete(key);
    }

    @Test
    void treatsMalformedCachedJsonAndUnavailableRedisAsMisses() {
        String key = "cms:content:v2:12:revision";
        when(values.get(key)).thenReturn("{broken").thenThrow(new RedisConnectionFailureException("offline"));
        assertNull(cache.get(12, "revision"));
        assertNull(cache.get(12, "revision"));
    }
}
