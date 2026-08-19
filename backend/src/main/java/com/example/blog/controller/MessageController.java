package com.example.blog.controller;

import com.example.blog.dto.MessageCreateRequest;
import com.example.blog.dto.MessageResponse;
import com.example.blog.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations/{conversationId}/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(
            @PathVariable Long conversationId,
            Authentication authentication,
            @Valid @RequestBody MessageCreateRequest request) {
        return messageService.send(conversationId, authentication.getName(), request);
    }

    @GetMapping
    public Page<MessageResponse> list(@PathVariable Long conversationId, Authentication authentication, Pageable pageable) {
        return messageService.list(conversationId, authentication.getName(), pageable);
    }
}
