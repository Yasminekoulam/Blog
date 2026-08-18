package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SeriesCreateRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 1000) String description) {
}
