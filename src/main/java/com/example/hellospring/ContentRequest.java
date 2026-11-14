package com.example.hellospring;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;

public record ContentRequest(
        @NotNull ContentType type,
        @NotBlank String title,
        String body,
        String author,
        Instant publishedAt,
        String url,
        @Positive Integer durationSeconds,
        String episodes
) {}
