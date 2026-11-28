package com.example.hellospring.content;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ContentRequest(
        @NotNull ContentType type,
        @NotBlank @Size(max = 255) String title,
        String body,
        @Size(max = 255) String author,
        Instant publishedAt,
        @Size(max = 255) String url,
        @Positive Integer durationSeconds,
        String episodes
) {}
