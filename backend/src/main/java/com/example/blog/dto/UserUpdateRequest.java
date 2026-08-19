package com.example.blog.dto;

import jakarta.validation.constraints.Size;

public record UserUpdateRequest(
        @Size(max = 255) String displayName,
        @Size(max = 1000) String bio,
        @Size(max = 1000) String avatarUrl) {
}
