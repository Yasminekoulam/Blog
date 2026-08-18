package com.example.blog.dto;

import jakarta.validation.constraints.Size;

public record SeriesUpdateRequest(
        @Size(max = 255) String title,
        @Size(max = 1000) String description) {
}
