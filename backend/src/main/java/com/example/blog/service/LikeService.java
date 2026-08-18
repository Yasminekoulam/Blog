package com.example.blog.service;

import com.example.blog.dto.LikeSummaryResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.model.Article;
import com.example.blog.model.Like;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.LikeRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LikeService {

    private final LikeRepository likeRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;

    public LikeService(LikeRepository likeRepository, ArticleRepository articleRepository, UserRepository userRepository) {
        this.likeRepository = likeRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void like(Long articleId, String username) {
        Article article = findPublishedArticleOrThrow(articleId);
        User user = findUserOrThrow(username);
        if (likeRepository.existsByUserIdAndArticleId(user.getId(), articleId)) {
            return;
        }

        Like like = new Like();
        like.setUser(user);
        like.setArticle(article);
        likeRepository.save(like);
    }

    @Transactional
    public void unlike(Long articleId, String username) {
        User user = findUserOrThrow(username);
        likeRepository.findByUserIdAndArticleId(user.getId(), articleId)
                .ifPresent(likeRepository::delete);
    }

    public LikeSummaryResponse getSummary(Long articleId, Authentication authentication) {
        if (!articleRepository.existsById(articleId)) {
            throw new ResourceNotFoundException("Article not found: " + articleId);
        }
        long count = likeRepository.countByArticleId(articleId);
        boolean likedByCaller = isRealUser(authentication)
                && likeRepository.existsByUserIdAndArticleId(findUserOrThrow(authentication.getName()).getId(), articleId);
        return new LikeSummaryResponse(count, likedByCaller);
    }

    private boolean isRealUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private Article findPublishedArticleOrThrow(Long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + articleId));
        if (article.getStatus() != ArticleStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Article not found: " + articleId);
        }
        return article;
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }
}
