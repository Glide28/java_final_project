package com.example.hellospring;

import jakarta.validation.Valid;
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
    public List<Content> list() { return contents.findAll(); }

    @GetMapping("/{id}")
    public Content get(@PathVariable long id) { return contents.findById(id); }

    @GetMapping("/{id}/view")
    public Content view(@PathVariable long id) {
        Content content = contents.findById(id);
        analytics.recordView(id);
        return content;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Content create(@Valid @RequestBody ContentRequest request) {
        return contents.create(request);
    }

    @PutMapping("/{id}")
    public Content update(@PathVariable long id, @Valid @RequestBody ContentRequest request) {
        return contents.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { contents.delete(id); }
}
