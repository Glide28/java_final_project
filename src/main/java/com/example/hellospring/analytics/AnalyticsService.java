package com.example.hellospring.analytics;

import com.example.hellospring.redis.RedisCircuit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private static final String VIEWS_KEY = "content:views";
    private static final String TOTAL_KEY = "analytics:views:total";
    private static final DefaultRedisScript<Long> RECORD_VIEW = new DefaultRedisScript<>("""
            if redis.call('SET', KEYS[1], '1', 'EX', 60, 'NX') then
                redis.call('ZINCRBY', KEYS[2], 1, ARGV[1])
                redis.call('INCR', KEYS[3])
                return 1
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final RedisCircuit circuit;

    public AnalyticsService(StringRedisTemplate redis, RedisCircuit circuit) {
        this.redis = redis;
        this.circuit = circuit;
    }

    public void recordView(long contentId, String sessionId) {
        String dedupKey = "cms:view:" + contentId + ":" + sessionId;
        circuit.execute(() -> redis.execute(RECORD_VIEW, List.of(dedupKey, VIEWS_KEY, TOTAL_KEY),
                Long.toString(contentId)), 0L);
    }

    public List<PopularContent> top(int limit) {
        Set<ZSetOperations.TypedTuple<String>> values =
                circuit.execute(() -> redis.opsForZSet().reverseRangeWithScores(VIEWS_KEY, 0, limit - 1L), null);
        if (values == null) {
            throw new AnalyticsUnavailableException();
        }
        List<PopularContent> ranking = new ArrayList<>();
        for (var value : values) {
            try {
                ranking.add(new PopularContent(Long.parseLong(value.getValue()),
                        value.getScore() == null ? 0 : value.getScore().longValue()));
            } catch (NumberFormatException failure) {
                log.warn("Ignoring invalid content ID in Redis popularity ranking");
            }
        }
        return ranking;
    }

    public record PopularContent(long contentId, long views) {}

    static class AnalyticsUnavailableException extends RuntimeException {
        AnalyticsUnavailableException() {
            super("Popularity ranking is temporarily unavailable");
        }
    }
}
