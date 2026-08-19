package com.example.blog.dto;

public record ReadingProgressResponse(Long articleId, int secondsSpent, int lastPositionPercent, boolean completed) {
}
