package com.example.hellospring;

import com.example.hellospring.content.Content;
import com.example.hellospring.content.ContentRepository;
import com.example.hellospring.content.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Locale;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
    @MockitoBean(answers = org.mockito.Answers.RETURNS_DEEP_STUBS)
    private StringRedisTemplate redis;

    @BeforeEach
    void resetStorage() {
        content.deleteAll();
    }

    @Test
    void paginatesDeterministicallyAndValidatesBounds() throws Exception {
        long first = insertContent("First");
        long second = insertContent("Second");
        long third = insertContent("Third");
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
        mvc.perform(get("/contents").param("page", "2147483647")).andExpect(status().isBadRequest());
        mvc.perform(get("/contents/{id}", first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("First"))
                .andExpect(jsonPath("$.version").doesNotExist());
    }

    @Test
    void differentiatesInvalidFieldsFromUniquenessConflicts() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials(EDITOR)))
                .andExpect(status().isCreated());
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(EDITOR.toUpperCase(Locale.ROOT))))
                .andExpect(status().isConflict());
        mvc.perform(post("/contents").with(httpBasic(EDITOR, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("type", "ARTICLE", "title", "a".repeat(256)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists());
    }

    @Test
    void rejectsAnonymousAndNonEditorWrites() throws Exception {
        mvc.perform(post("/contents")).andExpect(status().isUnauthorized());
        mvc.perform(put("/contents/1").with(user("reader").roles("READER"))).andExpect(status().isForbidden());
        mvc.perform(delete("/contents/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/messages")).andExpect(status().isUnauthorized());
        mvc.perform(post("/messages").with(user("reader").roles("READER"))).andExpect(status().isForbidden());
    }

    @Test
    void rejectsUpdatesBasedOnAStaleRowVersion() {
        long id = insertContent("Original");
        Content first = content.findById(id).orElseThrow();
        Content stale = content.findById(id).orElseThrow();
        first.setTitle("First committed change");
        content.saveAndFlush(first);
        stale.setTitle("Stale change");
        assertThrows(OptimisticLockingFailureException.class, () -> content.saveAndFlush(stale));
        assertEquals("First committed change", content.findById(id).orElseThrow().getTitle());
    }

    private long insertContent(String title) {
        Content item = new Content();
        item.setTitle(title);
        item.setType(ContentType.ARTICLE);
        return content.save(item).getId();
    }

    private String credentials(String email) {
        return json.writeValueAsString(Map.of("email", email, "password", PASSWORD));
    }
}
