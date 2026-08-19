package com.example.blog.dto;

import java.time.LocalDateTime;

public record CommentResponse(Long id, String content, Long authorId, String authorUsername, LocalDateTime createdAt) {
}
