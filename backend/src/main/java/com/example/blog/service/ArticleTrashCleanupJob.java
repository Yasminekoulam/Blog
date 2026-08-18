package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class ArticleTrashCleanupJob {

    private static final int RETENTION_DAYS = 30;

    private final ArticleRepository articleRepository;

    public ArticleTrashCleanupJob(ArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpiredTrash() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(RETENTION_DAYS);
        List<Article> expired = articleRepository.findByStatusAndTrashedAtBefore(ArticleStatus.TRASH, cutoff);
        articleRepository.deleteAll(expired);
    }
}
