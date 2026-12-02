package com.example.hellospring;

import com.example.hellospring.content.Content;
import com.example.hellospring.content.ContentRepository;
import com.example.hellospring.content.ContentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RedisIntegrationTests {
    @Container
    static final GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockitoSpyBean private ContentRepository repository;
    @MockitoSpyBean private StringRedisTemplate template;

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.connect-timeout", () -> "500ms");
        registry.add("spring.data.redis.timeout", () -> "350ms");
    }

    @Test
    void cachesDtoRanksDistinctViewsAndKeepsServingDuringAnOutage() throws Exception {
        long first = article("First");
        long second = article("Second");
        clearInvocations(repository);

        read(first, "First");
        read(first, "First");
        verify(repository, times(1)).findById(first);
        String key = "cms:content:v3:" + first;
        var dto = json.readTree(template.opsForValue().get(key));
        assertEquals("First", dto.path("title").asText());
        assertEquals("2026-11-28T10:00:00Z", dto.path("publishedAt").asText());
        assertFalse(dto.has("version"));
        Long ttl = template.getExpire(key, TimeUnit.SECONDS);
        assertNotNull(ttl);
        assertTrue(ttl > 0 && ttl <= 60);

        MockHttpSession viewer = new MockHttpSession();
        mvc.perform(get("/contents/{id}/view", first).session(viewer)).andExpect(status().isOk());
        assertNull(template.opsForZSet().score("content:views", Long.toString(first)));
        view(first, viewer);
        view(first, viewer);
        view(second, viewer);
        view(second, new MockHttpSession());
        mvc.perform(get("/analytics/top"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contentId").value(second))
                .andExpect(jsonPath("$[0].views").value(2))
                .andExpect(jsonPath("$[1].contentId").value(first))
                .andExpect(jsonPath("$[1].views").value(1));
        assertEquals("3", template.opsForValue().get("analytics:views:total"));

        update(first, "Revised");
        assertEquals(Boolean.FALSE, template.hasKey(key));
        read(first, "Revised");

        redis.stop();
        clearInvocations(template);
        read(first, "Revised");
        verify(template).opsForValue();
        clearInvocations(template);
        update(first, "Revised while offline");
        read(first, "Revised while offline");
        view(first, viewer);
        mvc.perform(get("/analytics/top")).andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"));
        verifyNoInteractions(template);
        mvc.perform(delete("/contents/{id}", first).with(user("editor").roles("EDITOR")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/contents/{id}", first)).andExpect(status().isNotFound());
    }

    private long article(String title) {
        Content item = new Content();
        item.setTitle(title);
        item.setType(ContentType.ARTICLE);
        item.setPublishedAt(Instant.parse("2026-11-28T10:00:00Z"));
        return repository.save(item).getId();
    }

    private void read(long id, String title) throws Exception {
        mvc.perform(get("/contents/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value(title));
    }

    private void view(long id, MockHttpSession session) throws Exception {
        mvc.perform(post("/contents/{id}/view", id).session(session)).andExpect(status().isOk());
    }

    private void update(long id, String title) throws Exception {
        mvc.perform(put("/contents/{id}", id).with(user("editor").roles("EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("title", title, "type", "ARTICLE"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value(title));
    }
}
