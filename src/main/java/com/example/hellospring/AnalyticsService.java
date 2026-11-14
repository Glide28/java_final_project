package com.example.hellospring;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class AnalyticsService {
    private static final String VIEWS_KEY = "content:views";
    private final StringRedisTemplate redis;

    public AnalyticsService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void recordView(long contentId) {
        redis.opsForZSet().incrementScore(VIEWS_KEY, Long.toString(contentId), 1);
        redis.opsForValue().increment("analytics:views:total");
    }

    public List<PopularContent> top(int limit) {
        Set<ZSetOperations.TypedTuple<String>> values =
                redis.opsForZSet().reverseRangeWithScores(VIEWS_KEY, 0, Math.max(0, limit - 1));
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .map(value -> new PopularContent(
                        Long.parseLong(value.getValue()),
                        value.getScore() == null ? 0 : value.getScore().longValue()))
                .toList();
    }

    public record PopularContent(long contentId, long views) {}
}
