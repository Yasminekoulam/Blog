package com.example.blog.controller;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.service.AuthorRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/author-requests")
public class AuthorRequestController {

    private final AuthorRequestService authorRequestService;

    public AuthorRequestController(AuthorRequestService authorRequestService) {
        this.authorRequestService = authorRequestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('READER')")
    public AuthorRequestResponse submit(
            Authentication authentication,
            @Valid @RequestBody AuthorRequestCreateRequest request) {
        return authorRequestService.submit(authentication.getName(), request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthorRequestResponse> listPending() {
        return authorRequestService.listPending();
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse approve(@PathVariable Long id, Authentication authentication) {
        return authorRequestService.approve(id, authentication.getName());
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse reject(@PathVariable Long id, Authentication authentication) {
        return authorRequestService.reject(id, authentication.getName());
    }
}
