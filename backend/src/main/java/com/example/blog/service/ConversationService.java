package com.example.blog.service;

import com.example.blog.dto.ConversationResponse;
import com.example.blog.dto.MessageResponse;
import com.example.blog.dto.StartConversationRequest;
import com.example.blog.exception.CannotMessageYourselfException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ConversationMapper;
import com.example.blog.mapper.MessageMapper;
import com.example.blog.model.Conversation;
import com.example.blog.model.User;
import com.example.blog.repository.ConversationRepository;
import com.example.blog.repository.MessageRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;

    public ConversationService(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            ConversationMapper conversationMapper,
            MessageMapper messageMapper) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
    }

    @Transactional
    public ConversationResponse startOrGet(String callerUsername, StartConversationRequest request) {
        User caller = findUserOrThrow(callerUsername);
        User recipient = findUserOrThrow(request.recipientUsername());
        if (caller.getId().equals(recipient.getId())) {
            throw new CannotMessageYourselfException();
        }

        User lower = caller.getId() < recipient.getId() ? caller : recipient;
        User higher = caller.getId() < recipient.getId() ? recipient : caller;

        Conversation conversation = conversationRepository
                .findByParticipantAIdAndParticipantBId(lower.getId(), higher.getId())
                .orElseGet(() -> {
                    Conversation created = new Conversation();
                    created.setParticipantA(lower);
                    created.setParticipantB(higher);
                    conversationRepository.save(created);
                    return created;
                });

        return toResponse(conversation, caller.getId());
    }

    public Page<ConversationResponse> listMine(String username, Pageable pageable) {
        User caller = findUserOrThrow(username);
        return conversationRepository
                .findByParticipantAIdOrParticipantBId(caller.getId(), caller.getId(), pageable)
                .map(conversation -> toResponse(conversation, caller.getId()));
    }

    private ConversationResponse toResponse(Conversation conversation, Long callerId) {
        MessageResponse lastMessage = messageRepository
                .findFirstByConversationIdOrderByCreatedAtDesc(conversation.getId())
                .map(messageMapper::toResponse)
                .orElse(null);
        return conversationMapper.toResponse(conversation, callerId, lastMessage);
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }
}
