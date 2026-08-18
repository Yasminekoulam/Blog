package com.example.blog.dto;

import com.example.blog.model.enums.ArticleStatus;

import java.time.LocalDateTime;
import java.util.Set;

public record ArticleResponse(
        Long id,
        String title,
        String slug,
        String excerpt,
        String content,
        String coverImageUrl,
        ArticleStatus status,
        boolean commentsEnabled,
        Long authorId,
        String authorUsername,
        Long categoryId,
        String categoryName,
        Set<String> tagNames,
        Long seriesId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
