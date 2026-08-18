package com.example.blog.service;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthorRequestService {

    private final AuthorRequestRepository authorRequestRepository;
    private final UserRepository userRepository;
    private final AuthorRequestMapper authorRequestMapper;

    public AuthorRequestService(
            AuthorRequestRepository authorRequestRepository,
            UserRepository userRepository,
            AuthorRequestMapper authorRequestMapper) {
        this.authorRequestRepository = authorRequestRepository;
        this.userRepository = userRepository;
        this.authorRequestMapper = authorRequestMapper;
    }

    @Transactional
    public AuthorRequestResponse submit(String username, AuthorRequestCreateRequest request) {
        User user = findUserOrThrow(username);
        if (authorRequestRepository.existsByUserIdAndStatus(user.getId(), AuthorRequestStatus.PENDING)) {
            throw new AuthorRequestAlreadyPendingException();
        }

        AuthorRequest authorRequest = new AuthorRequest();
        authorRequest.setUser(user);
        authorRequest.setMotivation(request.motivation());
        authorRequest.setStatus(AuthorRequestStatus.PENDING);
        authorRequestRepository.save(authorRequest);

        return authorRequestMapper.toResponse(authorRequest);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthorRequestResponse> listPending() {
        return authorRequestRepository.findByStatus(AuthorRequestStatus.PENDING).stream()
                .map(authorRequestMapper::toResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse approve(Long requestId, String adminUsername) {
        AuthorRequest request = findRequestOrThrow(requestId);
        requirePending(request);
        User admin = findUserOrThrow(adminUsername);

        request.getUser().setRole(Role.AUTHOR);
        request.setStatus(AuthorRequestStatus.APPROVED);
        request.setReviewedBy(admin);
        request.setReviewedAt(LocalDateTime.now());
        authorRequestRepository.save(request);

        return authorRequestMapper.toResponse(request);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse reject(Long requestId, String adminUsername) {
        AuthorRequest request = findRequestOrThrow(requestId);
        requirePending(request);
        User admin = findUserOrThrow(adminUsername);

        request.setStatus(AuthorRequestStatus.REJECTED);
        request.setReviewedBy(admin);
        request.setReviewedAt(LocalDateTime.now());
        authorRequestRepository.save(request);

        return authorRequestMapper.toResponse(request);
    }

    private void requirePending(AuthorRequest request) {
        if (request.getStatus() != AuthorRequestStatus.PENDING) {
            throw new InvalidAuthorRequestStateException(request.getId(), request.getStatus());
        }
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private AuthorRequest findRequestOrThrow(Long requestId) {
        return authorRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Author request not found: " + requestId));
    }
}
