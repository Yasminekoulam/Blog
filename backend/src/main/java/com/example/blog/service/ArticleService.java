package com.example.blog.service;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CategoryRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.util.SlugGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

@Service
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final SeriesRepository seriesRepository;
    private final ArticleMapper articleMapper;

    public ArticleService(
            ArticleRepository articleRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            TagRepository tagRepository,
            SeriesRepository seriesRepository,
            ArticleMapper articleMapper) {
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.seriesRepository = seriesRepository;
        this.articleMapper = articleMapper;
    }

    public Page<ArticleSummaryResponse> listPublished(Pageable pageable) {
        return articleRepository.findByStatus(ArticleStatus.PUBLISHED, pageable)
                .map(articleMapper::toSummary);
    }

    @PreAuthorize("hasRole('AUTHOR')")
    public Page<ArticleSummaryResponse> listMine(String username, Pageable pageable) {
        User author = findUserOrThrow(username);
        return articleRepository.findByAuthorId(author.getId(), pageable)
                .map(articleMapper::toSummary);
    }

    public ArticleResponse getById(Long id, Authentication authentication) {
        Article article = findArticleOrThrow(id);
        if (article.getStatus() == ArticleStatus.PUBLISHED) {
            return articleMapper.toResponse(article);
        }
        if (isRealUser(authentication) && canSeeUnpublished(article, currentUser(authentication))) {
            return articleMapper.toResponse(article);
        }
        throw new ResourceNotFoundException("Article not found: " + id);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse create(String username, ArticleCreateRequest request) {
        User author = findUserOrThrow(username);

        Article article = new Article();
        article.setTitle(request.title());
        article.setContent(request.content());
        article.setExcerpt(request.excerpt());
        article.setCoverImageUrl(request.coverImageUrl());
        article.setAuthor(author);
        article.setStatus(ArticleStatus.DRAFT);
        article.setSlug(SlugGenerator.generateUnique(request.title(), articleRepository::existsBySlug));
        applyCategory(article, request.categoryId());
        applyTags(article, request.tagIds());
        applySeries(article, request.seriesId(), author);

        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse update(Long id, String username, com.example.blog.dto.ArticleUpdateRequest request) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwner(article, requester);
        if (article.getStatus() == ArticleStatus.TRASH) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Cannot edit a trashed article; restore it first");
        }

        if (request.title() != null) {
            article.setTitle(request.title());
        }
        if (request.content() != null) {
            article.setContent(request.content());
        }
        if (request.excerpt() != null) {
            article.setExcerpt(request.excerpt());
        }
        if (request.coverImageUrl() != null) {
            article.setCoverImageUrl(request.coverImageUrl());
        }
        if (request.commentsEnabled() != null) {
            article.setCommentsEnabled(request.commentsEnabled());
        }
        if (request.categoryId() != null) {
            applyCategory(article, request.categoryId());
        }
        if (request.tagIds() != null) {
            applyTags(article, request.tagIds());
        }
        if (request.seriesId() != null) {
            applySeries(article, request.seriesId(), requester);
        }
        article.setUpdatedAt(java.time.LocalDateTime.now());

        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse publish(Long id, String username) {
        Article article = findArticleOrThrow(id);
        requireOwner(article, findUserOrThrow(username));
        if (article.getStatus() != ArticleStatus.DRAFT && article.getStatus() != ArticleStatus.PRIVATE) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.PUBLISHED);
        }
        if (article.getContent() == null || article.getContent().isBlank()) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Cannot publish an article with no content");
        }

        if (article.getPublishedAt() == null) {
            article.setPublishedAt(java.time.LocalDateTime.now());
        }
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse makePrivate(Long id, String username) {
        Article article = findArticleOrThrow(id);
        requireOwner(article, findUserOrThrow(username));
        if (article.getStatus() != ArticleStatus.DRAFT && article.getStatus() != ArticleStatus.PUBLISHED) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.PRIVATE);
        }

        article.setStatus(ArticleStatus.PRIVATE);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public ArticleResponse trash(Long id, String username) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwnerOrAdmin(article, requester);
        if (article.getStatus() == ArticleStatus.TRASH) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.TRASH);
        }

        article.setPreviousStatus(article.getStatus());
        article.setStatus(ArticleStatus.TRASH);
        article.setTrashedAt(java.time.LocalDateTime.now());
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public ArticleResponse restore(Long id, String username) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwnerOrAdmin(article, requester);
        if (article.getStatus() != ArticleStatus.TRASH || article.getPreviousStatus() == null) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Article is not in the trash");
        }

        article.setStatus(article.getPreviousStatus());
        article.setPreviousStatus(null);
        article.setTrashedAt(null);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    void applyCategory(Article article, Long categoryId) {
        if (categoryId == null) {
            article.setCategory(null);
            return;
        }
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        article.setCategory(category);
    }

    void applyTags(Article article, Set<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            article.setTags(new HashSet<>());
            return;
        }
        Set<Tag> tags = new HashSet<>();
        for (Long tagId : tagIds) {
            tags.add(tagRepository.findById(tagId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tag not found: " + tagId)));
        }
        article.setTags(tags);
    }

    void applySeries(Article article, Long seriesId, User requester) {
        if (seriesId == null) {
            article.setSeries(null);
            return;
        }
        Series series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found: " + seriesId));
        if (!series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("Cannot attach an article to another author's series");
        }
        article.setSeries(series);
    }

    boolean canSeeUnpublished(Article article, User requester) {
        return requester.getRole() == Role.ADMIN || article.getAuthor().getId().equals(requester.getId());
    }

    void requireOwner(Article article, User requester) {
        if (!article.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this article");
        }
    }

    void requireOwnerOrAdmin(Article article, User requester) {
        if (requester.getRole() != Role.ADMIN && !article.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this article");
        }
    }

    boolean isRealUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    User currentUser(Authentication authentication) {
        return findUserOrThrow(authentication.getName());
    }

    User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    Article findArticleOrThrow(Long id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + id));
    }
}
