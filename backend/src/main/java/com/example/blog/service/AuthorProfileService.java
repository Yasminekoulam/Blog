package com.example.blog.service;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.AuthorProfileResponse;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class AuthorProfileService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final SeriesRepository seriesRepository;
    private final ArticleMapper articleMapper;
    private final SeriesMapper seriesMapper;

    public AuthorProfileService(
            UserRepository userRepository,
            ArticleRepository articleRepository,
            SeriesRepository seriesRepository,
            ArticleMapper articleMapper,
            SeriesMapper seriesMapper) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.seriesRepository = seriesRepository;
        this.articleMapper = articleMapper;
        this.seriesMapper = seriesMapper;
    }

    public AuthorProfileResponse getProfile(String username) {
        User author = findAuthorOrThrow(username);
        return new AuthorProfileResponse(
                author.getId(), author.getUsername(), author.getDisplayName(),
                author.getBio(), author.getAvatarUrl(), author.getCreatedAt());
    }

    public Page<ArticleSummaryResponse> listArticles(String username, Pageable pageable) {
        User author = findAuthorOrThrow(username);
        return articleRepository.findByAuthorIdAndStatus(author.getId(), ArticleStatus.PUBLISHED, pageable)
                .map(articleMapper::toSummary);
    }

    public Page<SeriesResponse> listSeries(String username, Pageable pageable) {
        User author = findAuthorOrThrow(username);
        return seriesRepository.findByAuthorId(author.getId(), pageable)
                .map(seriesMapper::toResponse);
    }

    private User findAuthorOrThrow(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found: " + username));
        if (user.getRole() != Role.AUTHOR) {
            throw new ResourceNotFoundException("Author not found: " + username);
        }
        return user;
    }
}
