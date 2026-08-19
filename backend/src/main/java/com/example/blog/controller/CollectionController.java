package com.example.blog.controller;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.CollectionCreateRequest;
import com.example.blog.dto.CollectionResponse;
import com.example.blog.dto.CollectionUpdateRequest;
import com.example.blog.service.CollectionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/collections")
public class CollectionController {

    private final CollectionService collectionService;

    public CollectionController(CollectionService collectionService) {
        this.collectionService = collectionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CollectionResponse create(Authentication authentication, @Valid @RequestBody CollectionCreateRequest request) {
        return collectionService.create(authentication.getName(), request);
    }

    @GetMapping("/mine")
    public Page<CollectionResponse> listMine(Authentication authentication, Pageable pageable) {
        return collectionService.listMine(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public CollectionResponse getById(@PathVariable Long id, Authentication authentication) {
        return collectionService.getById(id, authentication.getName());
    }

    @PatchMapping("/{id}")
    public CollectionResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody CollectionUpdateRequest request) {
        return collectionService.update(id, authentication.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        collectionService.delete(id, authentication.getName());
    }

    @PostMapping("/{id}/articles/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addArticle(@PathVariable Long id, @PathVariable Long articleId, Authentication authentication) {
        collectionService.addArticle(id, articleId, authentication.getName());
    }

    @DeleteMapping("/{id}/articles/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeArticle(@PathVariable Long id, @PathVariable Long articleId, Authentication authentication) {
        collectionService.removeArticle(id, articleId, authentication.getName());
    }

    @GetMapping("/{id}/articles")
    public List<ArticleSummaryResponse> listArticles(@PathVariable Long id, Authentication authentication) {
        return collectionService.listArticles(id, authentication.getName());
    }
}
