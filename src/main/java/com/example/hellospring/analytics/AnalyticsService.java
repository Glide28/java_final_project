package com.example.hellospring.analytics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private static final String VIEWS_KEY = "content:views";
    private final StringRedisTemplate redis;

    public AnalyticsService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void recordView(long contentId) {
        try {
            redis.opsForZSet().incrementScore(VIEWS_KEY, Long.toString(contentId), 1);
            redis.opsForValue().increment("analytics:views:total");
        } catch (DataAccessException failure) {
            log.warn("Could not record view for content {} in Redis: {}", contentId,
                    failure.getClass().getSimpleName());
        }
    }

    public List<PopularContent> top(int limit) {
        Set<ZSetOperations.TypedTuple<String>> values;
        try {
            values = redis.opsForZSet().reverseRangeWithScores(VIEWS_KEY, 0, limit - 1L);
        } catch (DataAccessException failure) {
            log.warn("Could not read popularity ranking from Redis: {}", failure.getClass().getSimpleName());
            throw new AnalyticsUnavailableException(failure);
        }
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

    static class AnalyticsUnavailableException extends RuntimeException {
        AnalyticsUnavailableException(DataAccessException cause) {
            super("Popularity ranking is temporarily unavailable", cause);
        }
    }
}
