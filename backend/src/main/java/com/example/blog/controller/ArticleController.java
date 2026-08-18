package com.example.blog.controller;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.service.ArticleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse create(Authentication authentication, @Valid @RequestBody ArticleCreateRequest request) {
        return articleService.create(authentication.getName(), request);
    }

    @GetMapping("/{id}")
    public ArticleResponse getById(@PathVariable Long id, Authentication authentication) {
        return articleService.getById(id, authentication);
    }
}
