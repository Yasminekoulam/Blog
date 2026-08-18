package com.example.blog.service;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.CollectionCreateRequest;
import com.example.blog.dto.CollectionResponse;
import com.example.blog.dto.CollectionUpdateRequest;
import com.example.blog.exception.CollectionNameAlreadyExistsException;
import com.example.blog.exception.DefaultCollectionNotDeletableException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CollectionMapper;
import com.example.blog.model.Article;
import com.example.blog.model.ArticleCollection;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleCollectionRepository;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CollectionService {

    private final ArticleCollectionRepository collectionRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final CollectionMapper collectionMapper;
    private final ArticleMapper articleMapper;

    public CollectionService(
            ArticleCollectionRepository collectionRepository,
            ArticleRepository articleRepository,
            UserRepository userRepository,
            CollectionMapper collectionMapper,
            ArticleMapper articleMapper) {
        this.collectionRepository = collectionRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.collectionMapper = collectionMapper;
        this.articleMapper = articleMapper;
    }

    @Transactional
    public CollectionResponse create(String username, CollectionCreateRequest request) {
        User owner = findUserOrThrow(username);
        if (collectionRepository.existsByUserIdAndName(owner.getId(), request.name())) {
            throw new CollectionNameAlreadyExistsException(request.name());
        }

        ArticleCollection collection = new ArticleCollection();
        collection.setName(request.name());
        collection.setUser(owner);
        collection.setDefault(false);

        collectionRepository.save(collection);
        return collectionMapper.toResponse(collection);
    }

    public Page<CollectionResponse> listMine(String username, Pageable pageable) {
        User owner = findUserOrThrow(username);
        return collectionRepository.findByUserId(owner.getId(), pageable)
                .map(collectionMapper::toResponse);
    }

    public CollectionResponse getById(Long id, String username) {
        ArticleCollection collection = findCollectionOrThrow(id);
        requireOwner(collection, findUserOrThrow(username));
        return collectionMapper.toResponse(collection);
    }

    @Transactional
    public CollectionResponse update(Long id, String username, CollectionUpdateRequest request) {
        ArticleCollection collection = findCollectionOrThrow(id);
        requireOwner(collection, findUserOrThrow(username));

        collection.setName(request.name());
        collectionRepository.save(collection);
        return collectionMapper.toResponse(collection);
    }

    @Transactional
    public void delete(Long id, String username) {
        ArticleCollection collection = findCollectionOrThrow(id);
        requireOwner(collection, findUserOrThrow(username));
        if (collection.isDefault()) {
            throw new DefaultCollectionNotDeletableException();
        }
        collectionRepository.delete(collection);
    }

    @Transactional
    public void addArticle(Long collectionId, Long articleId, String username) {
        ArticleCollection collection = findCollectionOrThrow(collectionId);
        requireOwner(collection, findUserOrThrow(username));
        Article article = findPublishedArticleOrThrow(articleId);

        collection.getArticles().add(article);
        collectionRepository.save(collection);
    }

    @Transactional
    public void removeArticle(Long collectionId, Long articleId, String username) {
        ArticleCollection collection = findCollectionOrThrow(collectionId);
        requireOwner(collection, findUserOrThrow(username));
        collection.getArticles().removeIf(article -> article.getId().equals(articleId));
        collectionRepository.save(collection);
    }

    public List<ArticleSummaryResponse> listArticles(Long collectionId, String username) {
        ArticleCollection collection = findCollectionOrThrow(collectionId);
        requireOwner(collection, findUserOrThrow(username));
        return collection.getArticles().stream().map(articleMapper::toSummary).toList();
    }

    private Article findPublishedArticleOrThrow(Long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + articleId));
        if (article.getStatus() != ArticleStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Article not found: " + articleId);
        }
        return article;
    }

    private void requireOwner(ArticleCollection collection, User requester) {
        if (!collection.getUser().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this collection");
        }
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private ArticleCollection findCollectionOrThrow(Long id) {
        return collectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Collection not found: " + id));
    }
}
