package com.example.hellospring.content;

import com.example.hellospring.web.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Service
public class ContentService {
    private final ContentRepository repository;
    private final ContentCache cache;

    ContentService(ContentRepository repository, ContentCache cache) {
        this.repository = repository;
        this.cache = cache;
    }

    @Transactional(readOnly = true)
    public Page<ContentResponse> findPage(int page, int size) {
        return repository.findAll(PageRequest.of(page, size, Sort.by("id").ascending()))
                .map(ContentResponse::from);
    }

    @Transactional(readOnly = true)
    public ContentResponse findById(long id) {
        String revision = repository.findCacheRevision(id).orElse(null);
        if (revision != null) {
            ContentResponse cached = cache.get(id, revision);
            if (cached != null) {
                return cached;
            }
        }
        Content content = findEntity(id);
        ContentResponse response = ContentResponse.from(content);
        cache.save(response, content.getCacheRevision());
        return response;
    }

    @Transactional
    public ContentResponse create(ContentRequest request) {
        Content content = new Content();
        apply(content, request);
        return saveAndCache(content, null);
    }

    @Transactional
    public ContentResponse update(long id, ContentRequest request) {
        Content content = findEntity(id);
        String previousRevision = content.getCacheRevision();
        apply(content, request);
        return saveAndCache(content, previousRevision);
    }

    @Transactional
    public void delete(long id) {
        Content content = findEntity(id);
        String revision = content.getCacheRevision();
        repository.delete(content);
        afterCommit(() -> cache.remove(id, revision));
    }

    private Content findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Content not found: " + id));
    }

    private ContentResponse saveAndCache(Content content, String previousRevision) {
        String revision = UUID.randomUUID().toString();
        content.setCacheRevision(revision);
        ContentResponse response = ContentResponse.from(repository.save(content));
        afterCommit(() -> {
            cache.save(response, revision);
            cache.remove(response.id(), previousRevision);
        });
        return response;
    }

    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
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
