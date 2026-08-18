package com.example.blog.service;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.exception.AuthorRequestAlreadyPendingException;
import com.example.blog.exception.InvalidAuthorRequestStateException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.AuthorRequestMapper;
import com.example.blog.model.AuthorRequest;
import com.example.blog.model.User;
import com.example.blog.model.enums.AuthorRequestStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.AuthorRequestRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorRequestServiceTest {

    @Mock private AuthorRequestRepository authorRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorRequestMapper authorRequestMapper;

    private AuthorRequestService service;

    @BeforeEach
    void setUp() {
        service = new AuthorRequestService(authorRequestRepository, userRepository, authorRequestMapper);
    }

    @Test
    void submitCreatesPendingRequest() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(authorRequestRepository.existsByUserIdAndStatus(1L, AuthorRequestStatus.PENDING)).thenReturn(false);
        when(authorRequestMapper.toResponse(any())).thenReturn(null);

        service.submit("alice", new AuthorRequestCreateRequest("I love writing"));

        verify(authorRequestRepository).save(argThat(request ->
                request.getStatus() == AuthorRequestStatus.PENDING
                        && request.getMotivation().equals("I love writing")));
    }

    @Test
    void submitRejectsWhenAlreadyPending() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(authorRequestRepository.existsByUserIdAndStatus(1L, AuthorRequestStatus.PENDING)).thenReturn(true);

        assertThatThrownBy(() -> service.submit("alice", new AuthorRequestCreateRequest("again")))
                .isInstanceOf(AuthorRequestAlreadyPendingException.class);
        verify(authorRequestRepository, never()).save(any());
    }

    @Test
    void submitRejectsUnknownUser() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit("ghost", new AuthorRequestCreateRequest("motivation")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void approvePromotesUserToAuthor() {
        User requester = new User();
        requester.setId(1L);
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.PENDING);
        User admin = new User();
        admin.setUsername("admin");
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(authorRequestMapper.toResponse(request)).thenReturn(null);

        service.approve(10L, "admin");

        assertThat(requester.getRole()).isEqualTo(Role.AUTHOR);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.APPROVED);
        assertThat(request.getReviewedBy()).isEqualTo(admin);
    }

    @Test
    void rejectLeavesUserRoleUnchanged() {
        User requester = new User();
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.PENDING);
        User admin = new User();
        admin.setUsername("admin");
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(authorRequestMapper.toResponse(request)).thenReturn(null);

        service.reject(10L, "admin");

        assertThat(requester.getRole()).isEqualTo(Role.READER);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.REJECTED);
    }

    @Test
    void approveRejectsNonPendingRequest() {
        User requester = new User();
        requester.setId(1L);
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.APPROVED);
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.approve(10L, "admin"))
                .isInstanceOf(InvalidAuthorRequestStateException.class);

        assertThat(requester.getRole()).isEqualTo(Role.READER);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.APPROVED);
        verify(authorRequestRepository, never()).save(any());
    }

    @Test
    void rejectRejectsNonPendingRequest() {
        User requester = new User();
        requester.setId(1L);
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.REJECTED);
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.reject(10L, "admin"))
                .isInstanceOf(InvalidAuthorRequestStateException.class);

        assertThat(requester.getRole()).isEqualTo(Role.READER);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.REJECTED);
        verify(authorRequestRepository, never()).save(any());
    }

    @Test
    void listPendingMapsAllResults() {
        when(authorRequestRepository.findByStatus(AuthorRequestStatus.PENDING))
                .thenReturn(List.of(new AuthorRequest(), new AuthorRequest()));
        when(authorRequestMapper.toResponse(any())).thenReturn(null);

        List<?> result = service.listPending();

        assertThat(result).hasSize(2);
    }
}
