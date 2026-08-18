package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthorRequestCreateRequest(@NotBlank @Size(max = 1000) String motivation) {
}
