package com.example.blog.service;

import com.example.blog.dto.ReadingProgressHeartbeatRequest;
import com.example.blog.dto.ReadingProgressResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.model.Article;
import com.example.blog.model.ReadingProgress;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.ReadingProgressRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class ReadingProgressService {

    static final int COMPLETION_THRESHOLD_PERCENT = 90;

    private final ReadingProgressRepository readingProgressRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final ReadingProgressBuffer buffer;

    public ReadingProgressService(
            ReadingProgressRepository readingProgressRepository,
            ArticleRepository articleRepository,
            UserRepository userRepository,
            ReadingProgressBuffer buffer) {
        this.readingProgressRepository = readingProgressRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.buffer = buffer;
    }

    public void recordHeartbeat(Long articleId, String username, ReadingProgressHeartbeatRequest request) {
        Article article = findPublishedArticleOrThrow(articleId);
        User user = findUserOrThrow(username);
        buffer.recordHeartbeat(user.getId(), article.getId(), request.secondsDelta(), request.positionPercent());
    }

    public ReadingProgressResponse getMine(Long articleId, String username) {
        User user = findUserOrThrow(username);
        ReadingProgress persisted = readingProgressRepository
                .findByUserIdAndArticleId(user.getId(), articleId)
                .orElse(null);
        ReadingProgressBuffer.Snapshot pending = buffer.readPending(user.getId(), articleId);

        int persistedSeconds = persisted == null ? 0 : persisted.getSecondsSpent();
        int persistedPercent = persisted == null ? 0 : persisted.getLastPositionPercent();
        boolean persistedCompleted = persisted != null && persisted.isCompleted();

        int totalSeconds = persistedSeconds + pending.seconds();
        int maxPercent = Math.max(persistedPercent, pending.percent());
        boolean completed = persistedCompleted || maxPercent >= COMPLETION_THRESHOLD_PERCENT;

        return new ReadingProgressResponse(articleId, totalSeconds, maxPercent, completed);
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
