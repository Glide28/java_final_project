package com.example.hellospring.content;

import com.example.hellospring.analytics.AnalyticsService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/contents")
public class ContentController {
    private final ContentService contents;
    private final AnalyticsService analytics;

    public ContentController(ContentService contents, AnalyticsService analytics) {
        this.contents = contents;
        this.analytics = analytics;
    }

    @GetMapping
    public ContentPage list(@RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Use page >= 0, size between 1 and 100, and a valid offset");
        }
        Page<ContentResponse> result = contents.findPage(page, size);
        return new ContentPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    public record ContentPage(List<ContentResponse> items, int page, int size,
                              long totalElements, int totalPages) {}

    @GetMapping("/{id}")
    public ContentResponse get(@PathVariable long id) { return contents.findById(id); }

    @GetMapping("/{id}/view")
    public ContentResponse view(@PathVariable long id) {
        ContentResponse content = contents.findById(id);
        analytics.recordView(id);
        return content;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContentResponse create(@Valid @RequestBody ContentRequest request) {
        return contents.create(request);
    }

    @PutMapping("/{id}")
    public ContentResponse update(@PathVariable long id, @Valid @RequestBody ContentRequest request) {
        return contents.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { contents.delete(id); }
}
