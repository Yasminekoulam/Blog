package com.example.blog.controller;

import com.example.blog.dto.CommentCreateRequest;
import com.example.blog.dto.CommentResponse;
import com.example.blog.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles/{articleId}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(
            @PathVariable Long articleId,
            Authentication authentication,
            @Valid @RequestBody CommentCreateRequest request) {
        return commentService.create(articleId, authentication.getName(), request);
    }

    @GetMapping
    public Page<CommentResponse> list(@PathVariable Long articleId, Pageable pageable) {
        return commentService.list(articleId, pageable);
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long articleId, @PathVariable Long commentId, Authentication authentication) {
        commentService.delete(commentId, authentication.getName());
    }
}
