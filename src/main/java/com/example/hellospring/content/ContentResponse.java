package com.example.hellospring.content;

import java.time.Instant;

public record ContentResponse(
        Long id, ContentType type, String title, String body, String author,
        Instant publishedAt, String url, Integer durationSeconds, String episodes
) {
    static ContentResponse from(Content item) {
        return new ContentResponse(item.getId(), item.getType(), item.getTitle(),
                item.getBody(), item.getAuthor(), item.getPublishedAt(), item.getUrl(),
                item.getDurationSeconds(), item.getEpisodes());
    }
}
