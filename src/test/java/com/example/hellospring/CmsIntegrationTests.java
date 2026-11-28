package com.example.hellospring;

import com.example.hellospring.content.Content;
import com.example.hellospring.content.ContentRepository;
import com.example.hellospring.content.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CmsIntegrationTests {
    private static final String EDITOR = "cms-test@example.com";
    private static final String PASSWORD = "test-password";
    @Autowired private MockMvc mvc;
    @Autowired private ContentRepository content;
    @Autowired private ObjectMapper json;
    @MockitoBean private StringRedisTemplate redis;
    private final Map<String, String> redisData = new HashMap<>();
    private boolean redisOffline;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void configureStorage() {
        content.deleteAll();
        redisData.clear();
        redisOffline = false;
        ValueOperations<String, String> values = mock(ValueOperations.class);
        ZSetOperations<String, String> ranking = mock(ZSetOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(redis.opsForZSet()).thenReturn(ranking);
        when(values.get(anyString())).thenAnswer(call -> {
            requireRedis();
            return redisData.get(call.<String>getArgument(0));
        });
        doAnswer(call -> {
            requireRedis();
            redisData.put(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        when(redis.delete(anyString())).thenAnswer(call -> {
            requireRedis();
            return redisData.remove(call.<String>getArgument(0)) != null;
        });
        when(ranking.incrementScore(anyString(), anyString(), anyDouble())).thenAnswer(call -> {
            requireRedis();
            return 1.0;
        });
        when(ranking.reverseRangeWithScores(anyString(), anyLong(), anyLong())).thenAnswer(call -> {
            requireRedis();
            return java.util.Set.of();
        });
    }

    @Test
    void paginatesDeterministicallyAndValidatesBounds() throws Exception {
        long first = insertLegacyContent("First");
        long second = insertLegacyContent("Second");
        long third = insertLegacyContent("Third");
        mvc.perform(get("/contents").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value(first))
                .andExpect(jsonPath("$.items[1].id").value(second));
        mvc.perform(get("/contents").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(third));
        mvc.perform(get("/contents").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/contents").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/contents/{id}", first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("First"))
                .andExpect(jsonPath("$.cacheRevision").doesNotExist());
    }

    @Test
    void keepsCatalogWorkingThroughRedisOutageAndIgnoresOldCacheAfterRecovery() throws Exception {
        register(EDITOR + ".redis").andExpect(status().isCreated());
        String email = EDITOR + ".redis";
        long id = create(email, "Original");
        long otherId = create(email, "Other");
        String oldKey = redisData.keySet().stream().filter(key -> key.contains(":" + id + ":"))
                .findFirst().orElseThrow();
        assertEquals(2, redisData.size());

        redisOffline = true;
        mvc.perform(get("/contents/{id}/view", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Original"));
        mvc.perform(get("/analytics/top"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"));
        update(email, id, "Revised while offline").andExpect(status().isOk());
        mvc.perform(get("/contents/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Revised while offline"));
        assertTrue(redisData.containsKey(oldKey));

        redisOffline = false;
        mvc.perform(get("/contents/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Revised while offline"));
        update(email, id, "Revised while online").andExpect(status().isOk());
        assertTrue(redisData.values().stream().anyMatch(value -> value.contains("Revised while online")));
        assertTrue(redisData.keySet().stream().anyMatch(key -> key.contains(":" + otherId + ":")));
        mvc.perform(delete("/contents/{id}", id).with(httpBasic(email, PASSWORD)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/contents/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void differentiatesInvalidFieldsFromUniquenessConflicts() throws Exception {
        register(EDITOR).andExpect(status().isCreated());
        register(EDITOR.toUpperCase(java.util.Locale.ROOT)).andExpect(status().isConflict());
        mvc.perform(post("/contents").with(httpBasic(EDITOR, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("a".repeat(256))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists());
    }

    private void requireRedis() {
        if (redisOffline) {
            throw new RedisConnectionFailureException("test Redis outage");
        }
    }

    private long insertLegacyContent(String title) {
        Content item = new Content();
        item.setTitle(title);
        item.setType(ContentType.ARTICLE);
        return content.save(item).getId();
    }

    private ResultActions register(String email) throws Exception {
        return mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD))));
    }

    private long create(String email, String title) throws Exception {
        String body = mvc.perform(post("/contents").with(httpBasic(email, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(payload(title)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("id").asLong();
    }

    private ResultActions update(String email, long id, String title) throws Exception {
        return mvc.perform(put("/contents/{id}", id).with(httpBasic(email, PASSWORD))
                .contentType(MediaType.APPLICATION_JSON).content(payload(title)));
    }

    private String payload(String title) {
        return json.writeValueAsString(Map.of("type", "ARTICLE", "title", title));
    }
}
