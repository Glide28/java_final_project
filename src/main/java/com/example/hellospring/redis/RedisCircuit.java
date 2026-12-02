package com.example.hellospring.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

@Component
public class RedisCircuit {
    private static final Logger log = LoggerFactory.getLogger(RedisCircuit.class);
    private final long cooldownNanos;
    private Long retryAt;
    private boolean probing;
    private long generation;

    public RedisCircuit(@Value("${cms.redis.cooldown:5s}") Duration cooldown) {
        cooldownNanos = cooldown.toNanos();
    }

    public <T> T execute(Supplier<T> operation, T fallback) {
        long attempt;
        boolean probe;
        synchronized (this) {
            probe = retryAt != null;
            if (probe && (probing || System.nanoTime() - retryAt < 0)) {
                return fallback;
            }
            probing = probe;
            attempt = generation;
        }
        try {
            T result = operation.get();
            if (probe) {
                synchronized (this) {
                    retryAt = null;
                    probing = false;
                }
            }
            return result;
        } catch (DataAccessException failure) {
            synchronized (this) {
                if (attempt == generation) {
                    retryAt = System.nanoTime() + cooldownNanos;
                    generation++;
                    probing = false;
                    log.warn("Redis unavailable, pausing calls: {}", failure.getClass().getSimpleName());
                }
            }
            return fallback;
        } finally {
            if (probe) {
                synchronized (this) {
                    if (attempt == generation && retryAt != null) {
                        probing = false;
                    }
                }
            }
        }
    }
}
