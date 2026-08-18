package com.example.blog.controller;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.ArticleUpdateRequest;
import com.example.blog.service.ArticleService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    @GetMapping
    public Page<ArticleSummaryResponse> listPublished(Pageable pageable) {
        return articleService.listPublished(pageable);
    }

    @GetMapping("/mine")
    public Page<ArticleSummaryResponse> listMine(Authentication authentication, Pageable pageable) {
        return articleService.listMine(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public ArticleResponse getById(@PathVariable Long id, Authentication authentication) {
        return articleService.getById(id, authentication);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse create(Authentication authentication, @Valid @RequestBody ArticleCreateRequest request) {
        return articleService.create(authentication.getName(), request);
    }

    @PatchMapping("/{id}")
    public ArticleResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody ArticleUpdateRequest request) {
        return articleService.update(id, authentication.getName(), request);
    }

    @PostMapping("/{id}/publish")
    public ArticleResponse publish(@PathVariable Long id, Authentication authentication) {
        return articleService.publish(id, authentication.getName());
    }

    @PostMapping("/{id}/make-private")
    public ArticleResponse makePrivate(@PathVariable Long id, Authentication authentication) {
        return articleService.makePrivate(id, authentication.getName());
    }

    @PostMapping("/{id}/trash")
    public ArticleResponse trash(@PathVariable Long id, Authentication authentication) {
        return articleService.trash(id, authentication.getName());
    }

    @PostMapping("/{id}/restore")
    public ArticleResponse restore(@PathVariable Long id, Authentication authentication) {
        return articleService.restore(id, authentication.getName());
    }
}
