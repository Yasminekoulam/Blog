package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;

public record StartConversationRequest(@NotBlank String recipientUsername) {
}
