package com.example.blog.dto;

import java.time.LocalDateTime;

public record AuthorRequestResponse(
        Long id,
        String username,
        String status,
        String motivation,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt) {
}
