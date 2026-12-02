package com.example.hellospring.content;

import com.example.hellospring.web.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ContentService {
    private final ContentRepository repository;
    private final ContentCache cache;
    private final TransactionTemplate writes;

    ContentService(ContentRepository repository, ContentCache cache, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.cache = cache;
        this.writes = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public Page<ContentResponse> findPage(int page, int size) {
        return repository.findAll(PageRequest.of(page, size, Sort.by("id").ascending()))
                .map(ContentResponse::from);
    }

    public ContentResponse findById(long id) {
        ContentResponse cached = cache.get(id);
        if (cached != null) {
            return cached;
        }
        ContentResponse response = ContentResponse.from(findEntity(id));
        cache.save(response);
        return response;
    }

    public ContentResponse create(ContentRequest request) {
        return writes.execute(status -> {
            Content content = new Content();
            apply(content, request);
            return ContentResponse.from(repository.save(content));
        });
    }

    public ContentResponse update(long id, ContentRequest request) {
        ContentResponse response = writes.execute(status -> {
            Content content = findEntity(id);
            apply(content, request);
            return ContentResponse.from(content);
        });
        cache.remove(id);
        return response;
    }

    public void delete(long id) {
        writes.executeWithoutResult(status -> repository.delete(findEntity(id)));
        cache.remove(id);
    }

    private Content findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Content not found: " + id));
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
