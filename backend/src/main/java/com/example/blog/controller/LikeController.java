package com.example.blog.controller;

import com.example.blog.dto.LikeSummaryResponse;
import com.example.blog.service.LikeService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles/{id}")
public class LikeController {

    private final LikeService likeService;

    public LikeController(LikeService likeService) {
        this.likeService = likeService;
    }

    @PostMapping("/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void like(@PathVariable Long id, Authentication authentication) {
        likeService.like(id, authentication.getName());
    }

    @DeleteMapping("/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlike(@PathVariable Long id, Authentication authentication) {
        likeService.unlike(id, authentication.getName());
    }

    @GetMapping("/likes")
    public LikeSummaryResponse getSummary(@PathVariable Long id, Authentication authentication) {
        return likeService.getSummary(id, authentication);
    }
}
