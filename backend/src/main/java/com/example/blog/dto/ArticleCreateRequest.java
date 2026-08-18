package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record ArticleCreateRequest(
        @NotBlank @Size(max = 255) String title,
        String content,
        @Size(max = 500) String excerpt,
        String coverImageUrl,
        Long categoryId,
        Set<Long> tagIds,
        Long seriesId) {
}
