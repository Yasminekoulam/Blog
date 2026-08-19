package com.example.blog.service;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock private ConversationRepository conversationRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private UserRepository userRepository;
    @Mock private ConversationMapper conversationMapper;
    @Mock private MessageMapper messageMapper;

    private ConversationService service;

    @BeforeEach
    void setUp() {
        service = new ConversationService(
                conversationRepository, messageRepository, userRepository, conversationMapper, messageMapper);
    }

    @Test
    void startOrGetRejectsSelfConversation() {
        User alice = new User();
        alice.setId(1L);
        alice.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> service.startOrGet("alice", new StartConversationRequest("alice")))
                .isInstanceOf(CannotMessageYourselfException.class);
    }

    @Test
    void startOrGetRejectsUnknownRecipient() {
        User alice = new User();
        alice.setId(1L);
        alice.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.startOrGet("alice", new StartConversationRequest("ghost")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void startOrGetCanonicallyOrdersParticipantsRegardlessOfInitiator() {
        User alice = new User();
        alice.setId(5L);
        alice.setUsername("alice");
        User bob = new User();
        bob.setId(2L);
        bob.setUsername("bob");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(bob));
        when(conversationRepository.findByParticipantAIdAndParticipantBId(2L, 5L)).thenReturn(Optional.empty());
        when(messageRepository.findFirstByConversationIdOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());
        when(conversationMapper.toResponse(any(), any(), any())).thenReturn(null);

        service.startOrGet("alice", new StartConversationRequest("bob"));

        verify(conversationRepository).save(argThat(c -> c.getParticipantA() == bob && c.getParticipantB() == alice));
    }

    @Test
    void startOrGetReturnsExistingConversationWithoutCreatingDuplicate() {
        User alice = new User();
        alice.setId(5L);
        alice.setUsername("alice");
        User bob = new User();
        bob.setId(2L);
        bob.setUsername("bob");
        Conversation existing = new Conversation();
        existing.setId(99L);
        existing.setParticipantA(bob);
        existing.setParticipantB(alice);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(bob));
        when(conversationRepository.findByParticipantAIdAndParticipantBId(2L, 5L)).thenReturn(Optional.of(existing));
        when(messageRepository.findFirstByConversationIdOrderByCreatedAtDesc(99L)).thenReturn(Optional.empty());
        when(conversationMapper.toResponse(any(), any(), any())).thenReturn(null);

        service.startOrGet("alice", new StartConversationRequest("bob"));

        verify(conversationRepository, never()).save(any());
    }
}
