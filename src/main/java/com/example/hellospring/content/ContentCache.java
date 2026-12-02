package com.example.hellospring.content;

import com.example.hellospring.redis.RedisCircuit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Component
class ContentCache {
    private static final Logger log = LoggerFactory.getLogger(ContentCache.class);
    private static final Duration TTL = Duration.ofSeconds(60);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final RedisCircuit circuit;

    ContentCache(StringRedisTemplate redis, ObjectMapper json, RedisCircuit circuit) {
        this.redis = redis;
        this.json = json;
        this.circuit = circuit;
    }

    ContentResponse get(long id) {
        String value = circuit.execute(() -> redis.opsForValue().get(key(id)), null);
        if (value == null) {
            return null;
        }
        try {
            return json.readValue(value, ContentResponse.class);
        } catch (JacksonException failure) {
            log.warn("Invalid cached JSON for content {}", id);
            return null;
        }
    }

    void save(ContentResponse value) {
        try {
            String serialized = json.writeValueAsString(value);
            circuit.execute(() -> redis.opsForValue().setIfAbsent(key(value.id()), serialized, TTL), false);
        } catch (JacksonException failure) {
            log.warn("Could not serialize content {}", value.id());
        }
    }

    void remove(long id) {
        circuit.execute(() -> redis.delete(key(id)), false);
    }

    private String key(long id) {
        return "cms:content:v3:" + id;
    }
}
