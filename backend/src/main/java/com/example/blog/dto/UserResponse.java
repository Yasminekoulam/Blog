package com.example.blog.dto;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String username,
        String email,
        String role,
        String displayName,
        String bio,
        String avatarUrl,
        LocalDateTime createdAt) {
}
