package com.example.blog.controller;

import com.example.blog.dto.ConversationResponse;
import com.example.blog.dto.StartConversationRequest;
import com.example.blog.service.ConversationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse startOrGet(Authentication authentication, @Valid @RequestBody StartConversationRequest request) {
        return conversationService.startOrGet(authentication.getName(), request);
    }

    @GetMapping("/mine")
    public Page<ConversationResponse> listMine(Authentication authentication, Pageable pageable) {
        return conversationService.listMine(authentication.getName(), pageable);
    }
}
