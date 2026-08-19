package com.example.blog.mapper;

import com.example.blog.dto.ConversationResponse;
import com.example.blog.dto.MessageResponse;
import com.example.blog.model.Conversation;
import com.example.blog.model.User;
import org.springframework.stereotype.Component;

@Component
public class ConversationMapper {

    public ConversationResponse toResponse(Conversation conversation, Long callerId, MessageResponse lastMessage) {
        User other = conversation.getParticipantA().getId().equals(callerId)
                ? conversation.getParticipantB()
                : conversation.getParticipantA();
        return new ConversationResponse(conversation.getId(), other.getUsername(), conversation.getCreatedAt(), lastMessage);
    }
}
