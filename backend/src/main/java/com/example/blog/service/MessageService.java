package com.example.blog.service;

import com.example.blog.dto.MessageCreateRequest;
import com.example.blog.dto.MessageResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.MessageMapper;
import com.example.blog.model.Conversation;
import com.example.blog.model.Message;
import com.example.blog.model.User;
import com.example.blog.repository.ConversationRepository;
import com.example.blog.repository.MessageRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final MessageMapper messageMapper;
    private final SimpMessagingTemplate messagingTemplate;

    public MessageService(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            MessageMapper messageMapper,
            SimpMessagingTemplate messagingTemplate) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.messageMapper = messageMapper;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public MessageResponse send(Long conversationId, String username, MessageCreateRequest request) {
        Conversation conversation = findConversationOrThrow(conversationId);
        User sender = findUserOrThrow(username);
        requireParticipant(conversation, sender);

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setContent(request.content());

        messageRepository.save(message);
        MessageResponse response = messageMapper.toResponse(message);

        User recipient = conversation.getParticipantA().getId().equals(sender.getId())
                ? conversation.getParticipantB()
                : conversation.getParticipantA();
        messagingTemplate.convertAndSendToUser(recipient.getUsername(), "/queue/messages", response);

        return response;
    }

    public Page<MessageResponse> list(Long conversationId, String username, Pageable pageable) {
        Conversation conversation = findConversationOrThrow(conversationId);
        User caller = findUserOrThrow(username);
        requireParticipant(conversation, caller);

        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId, pageable)
                .map(messageMapper::toResponse);
    }

    private void requireParticipant(Conversation conversation, User user) {
        boolean isParticipant = conversation.getParticipantA().getId().equals(user.getId())
                || conversation.getParticipantB().getId().equals(user.getId());
        if (!isParticipant) {
            throw new AccessDeniedException("You are not a participant in this conversation");
        }
    }

    private Conversation findConversationOrThrow(Long id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + id));
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }
}
