package com.example.blog.controller;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.AuthorProfileResponse;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.service.AuthorProfileService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/authors")
public class AuthorController {

    private final AuthorProfileService authorProfileService;

    public AuthorController(AuthorProfileService authorProfileService) {
        this.authorProfileService = authorProfileService;
    }

    @GetMapping("/{username}")
    public AuthorProfileResponse getProfile(@PathVariable String username) {
        return authorProfileService.getProfile(username);
    }

    @GetMapping("/{username}/articles")
    public Page<ArticleSummaryResponse> listArticles(@PathVariable String username, Pageable pageable) {
        return authorProfileService.listArticles(username, pageable);
    }

    @GetMapping("/{username}/series")
    public Page<SeriesResponse> listSeries(@PathVariable String username, Pageable pageable) {
        return authorProfileService.listSeries(username, pageable);
    }
}
