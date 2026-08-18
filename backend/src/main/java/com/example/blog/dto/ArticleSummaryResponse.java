package com.example.blog.dto;

import com.example.blog.model.enums.ArticleStatus;

import java.time.LocalDateTime;
import java.util.Set;

public record ArticleSummaryResponse(
        Long id,
        String title,
        String slug,
        String excerpt,
        String coverImageUrl,
        ArticleStatus status,
        Long authorId,
        String authorUsername,
        Long categoryId,
        String categoryName,
        Set<String> tagNames,
        Long seriesId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt) {
}
