package com.example.hellospring.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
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

    ContentCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    ContentResponse get(long id, String revision) {
        try {
            String value = redis.opsForValue().get(key(id, revision));
            return value == null ? null : json.readValue(value, ContentResponse.class);
        } catch (DataAccessException | JacksonException failure) {
            log.warn("Could not read content {} from Redis: {}", id, failure.getClass().getSimpleName());
            return null;
        }
    }

    void save(ContentResponse value, String revision) {
        if (revision == null) {
            return;
        }
        try {
            redis.opsForValue().set(key(value.id(), revision), json.writeValueAsString(value), TTL);
        } catch (DataAccessException | JacksonException failure) {
            log.warn("Could not cache content {} in Redis: {}", value.id(), failure.getClass().getSimpleName());
        }
    }

    void remove(long id, String revision) {
        if (revision == null) {
            return;
        }
        try {
            redis.delete(key(id, revision));
        } catch (DataAccessException failure) {
            log.warn("Could not evict content {} from Redis: {}", id, failure.getClass().getSimpleName());
        }
    }

    private String key(long id, String revision) {
        return "cms:content:v2:" + id + ":" + revision;
    }
}
