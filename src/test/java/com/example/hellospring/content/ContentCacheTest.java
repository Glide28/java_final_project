package com.example.hellospring.content;

import com.example.hellospring.redis.RedisCircuit;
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
    private final ContentCache cache = new ContentCache(redis, JsonMapper.builder().build(), new RedisCircuit(Duration.ofSeconds(5)));

    @BeforeEach
    void configureRedis() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    void storesOnlyTheDtoAsJsonWithTtlAndReadsItBack() {
        String key = "cms:content:v3:12";
        ContentResponse dto = new ContentResponse(12L, ContentType.ARTICLE, "Title", "Text",
                "Author", Instant.parse("2026-11-28T10:00:00Z"), null, null, null);
        AtomicReference<String> stored = new AtomicReference<>();
        when(values.setIfAbsent(eq(key), anyString(), eq(Duration.ofSeconds(60)))).thenAnswer(call -> {
            stored.set(call.getArgument(1));
            return true;
        });
        when(values.get(key)).thenAnswer(call -> stored.get());

        cache.save(dto);
        assertEquals(dto, cache.get(12));
        assertNull(cache.get(13));
        cache.remove(12);
        verify(redis).delete(key);
    }

    @Test
    void treatsMalformedCachedJsonAndUnavailableRedisAsMisses() {
        String key = "cms:content:v3:12";
        when(values.get(key)).thenReturn("{broken").thenThrow(new RedisConnectionFailureException("offline"));
        assertNull(cache.get(12));
        assertNull(cache.get(12));
        assertNull(cache.get(12));
        verify(values, times(2)).get(key);
    }
}
