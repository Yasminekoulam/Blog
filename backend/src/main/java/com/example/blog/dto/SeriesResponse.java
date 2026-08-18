package com.example.blog.dto;

import java.time.LocalDateTime;

public record SeriesResponse(
        Long id,
        String title,
        String slug,
        String description,
        Long authorId,
        LocalDateTime createdAt) {
}
