package com.example.blog.controller;

import com.example.blog.dto.ReadingProgressHeartbeatRequest;
import com.example.blog.dto.ReadingProgressResponse;
import com.example.blog.service.ReadingProgressService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles/{id}/reading-progress")
public class ReadingProgressController {

    private final ReadingProgressService readingProgressService;

    public ReadingProgressController(ReadingProgressService readingProgressService) {
        this.readingProgressService = readingProgressService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recordHeartbeat(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody ReadingProgressHeartbeatRequest request) {
        readingProgressService.recordHeartbeat(id, authentication.getName(), request);
    }

    @GetMapping("/mine")
    public ReadingProgressResponse getMine(@PathVariable Long id, Authentication authentication) {
        return readingProgressService.getMine(id, authentication.getName());
    }
}
