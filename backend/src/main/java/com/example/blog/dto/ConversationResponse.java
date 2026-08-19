package com.example.blog.dto;

import java.time.LocalDateTime;

public record ConversationResponse(
        Long id, String otherParticipantUsername, LocalDateTime createdAt, MessageResponse lastMessage) {
}
