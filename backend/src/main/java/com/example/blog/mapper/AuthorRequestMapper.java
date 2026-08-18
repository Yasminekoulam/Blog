package com.example.blog.mapper;

import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.model.AuthorRequest;
import org.springframework.stereotype.Component;

@Component
public class AuthorRequestMapper {

    public AuthorRequestResponse toResponse(AuthorRequest request) {
        return new AuthorRequestResponse(
                request.getId(),
                request.getUser().getUsername(),
                request.getStatus().name(),
                request.getMotivation(),
                request.getCreatedAt(),
                request.getReviewedAt());
    }
}
