package com.example.blog.dto;

import java.time.LocalDateTime;

public record CollectionResponse(Long id, String name, boolean isDefault, LocalDateTime createdAt) {
}
