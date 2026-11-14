package com.example.hellospring;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ContentService {
    private final ContentRepository repository;

    public ContentService(ContentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Content> findAll() {
        return repository.findAll();
    }

    @Cacheable(cacheNames = "content", key = "#id")
    @Transactional(readOnly = true)
    public Content findById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Content not found: " + id));
    }

    @CacheEvict(cacheNames = "content", allEntries = true)
    @Transactional
    public Content create(ContentRequest request) {
        Content content = new Content();
        apply(content, request);
        return repository.save(content);
    }

    @CacheEvict(cacheNames = "content", key = "#id")
    @Transactional
    public Content update(long id, ContentRequest request) {
        Content content = findById(id);
        apply(content, request);
        return repository.save(content);
    }

    @CacheEvict(cacheNames = "content", key = "#id")
    @Transactional
    public void delete(long id) {
        Content content = findById(id);
        repository.delete(content);
    }

    private void apply(Content content, ContentRequest request) {
        content.setType(request.type());
        content.setTitle(request.title().trim());
        content.setBody(request.body());
        content.setAuthor(request.author());
        content.setPublishedAt(request.publishedAt());
        content.setUrl(request.url());
        content.setDurationSeconds(request.durationSeconds());
        content.setEpisodes(request.episodes());
    }
}
