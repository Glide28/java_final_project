package com.example.hellospring.content;

import com.example.hellospring.analytics.AnalyticsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
    public ContentPage list(@RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page offset is too large");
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
    public ContentResponse view(@PathVariable long id) { return contents.findById(id); }

    @PostMapping("/{id}/view")
    public ContentResponse recordView(@PathVariable long id, HttpServletRequest request) {
        ContentResponse content = contents.findById(id);
        analytics.recordView(id, request.getSession().getId());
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
