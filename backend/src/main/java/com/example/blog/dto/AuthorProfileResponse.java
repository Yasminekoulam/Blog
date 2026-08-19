package com.example.blog.dto;

import java.time.LocalDateTime;

public record AuthorProfileResponse(
        Long id,
        String username,
        String displayName,
        String bio,
        String avatarUrl,
        LocalDateTime createdAt) {
}
