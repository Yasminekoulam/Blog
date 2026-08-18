package com.example.blog.controller;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.service.SeriesService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/series")
public class SeriesController {

    private final SeriesService seriesService;

    public SeriesController(SeriesService seriesService) {
        this.seriesService = seriesService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SeriesResponse create(Authentication authentication, @Valid @RequestBody SeriesCreateRequest request) {
        return seriesService.create(authentication.getName(), request);
    }

    @GetMapping("/mine")
    public Page<SeriesResponse> listMine(Authentication authentication, Pageable pageable) {
        return seriesService.listMine(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public SeriesResponse getById(@PathVariable Long id, Authentication authentication) {
        return seriesService.getById(id, authentication.getName());
    }

    @PatchMapping("/{id}")
    public SeriesResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody SeriesUpdateRequest request) {
        return seriesService.update(id, authentication.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        seriesService.delete(id, authentication.getName());
    }
}
