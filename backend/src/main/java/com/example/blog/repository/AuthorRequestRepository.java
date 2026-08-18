package com.example.blog.repository;

import com.example.blog.model.AuthorRequest;
import com.example.blog.model.enums.AuthorRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthorRequestRepository extends JpaRepository<AuthorRequest, Long> {
    boolean existsByUserIdAndStatus(Long userId, AuthorRequestStatus status);
    List<AuthorRequest> findByStatus(AuthorRequestStatus status);
}
