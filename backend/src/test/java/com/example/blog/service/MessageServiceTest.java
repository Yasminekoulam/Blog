package com.example.blog.service;

import com.example.blog.dto.MessageCreateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.MessageMapper;
import com.example.blog.model.Conversation;
import com.example.blog.model.User;
import com.example.blog.repository.ConversationRepository;
import com.example.blog.repository.MessageRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock private ConversationRepository conversationRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private UserRepository userRepository;
    @Mock private MessageMapper messageMapper;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private MessageService service;

    @BeforeEach
    void setUp() {
        service = new MessageService(
                conversationRepository, messageRepository, userRepository, messageMapper, messagingTemplate);
    }

    @Test
    void sendRejectsNonParticipant() {
        User a = new User();
        a.setId(1L);
        User b = new User();
        b.setId(2L);
        User stranger = new User();
        stranger.setId(3L);
        stranger.setUsername("mallory");
        Conversation conversation = new Conversation();
        conversation.setId(5L);
        conversation.setParticipantA(a);
        conversation.setParticipantB(b);
        when(conversationRepository.findById(5L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.send(5L, "mallory", new MessageCreateRequest("hi")))
                .isInstanceOf(AccessDeniedException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void sendRejectsUnknownConversation() {
        when(conversationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.send(99L, "alice", new MessageCreateRequest("hi")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void sendPersistsMessageAuthoredByCaller() {
        User a = new User();
        a.setId(1L);
        a.setUsername("alice");
        User b = new User();
        b.setId(2L);
        b.setUsername("bob");
        Conversation conversation = new Conversation();
        conversation.setId(5L);
        conversation.setParticipantA(a);
        conversation.setParticipantB(b);
        when(conversationRepository.findById(5L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(a));
        when(messageMapper.toResponse(any())).thenReturn(null);

        service.send(5L, "alice", new MessageCreateRequest("hello bob"));

        verify(messageRepository).save(argThat(message ->
                message.getContent().equals("hello bob")
                        && message.getSender() == a
                        && message.getConversation() == conversation));
    }

    @Test
    void sendPushesToRecipientOverStomp() {
        User a = new User();
        a.setId(1L);
        a.setUsername("alice");
        User b = new User();
        b.setId(2L);
        b.setUsername("bob");
        Conversation conversation = new Conversation();
        conversation.setId(5L);
        conversation.setParticipantA(a);
        conversation.setParticipantB(b);
        when(conversationRepository.findById(5L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(a));
        var response = new com.example.blog.dto.MessageResponse(1L, 5L, 1L, "alice", "hello bob", java.time.LocalDateTime.now());
        when(messageMapper.toResponse(any())).thenReturn(response);

        service.send(5L, "alice", new MessageCreateRequest("hello bob"));

        verify(messagingTemplate).convertAndSendToUser("bob", "/queue/messages", response);
    }

    @Test
    void listRejectsNonParticipant() {
        User a = new User();
        a.setId(1L);
        User b = new User();
        b.setId(2L);
        User stranger = new User();
        stranger.setId(3L);
        stranger.setUsername("mallory");
        Conversation conversation = new Conversation();
        conversation.setId(5L);
        conversation.setParticipantA(a);
        conversation.setParticipantB(b);
        when(conversationRepository.findById(5L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.list(5L, "mallory", org.springframework.data.domain.PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class);
    }
}
