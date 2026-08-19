package com.example.blog.service;

import com.example.blog.model.ReadingProgress;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.ReadingProgressRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class ReadingProgressFlushJob {

    private final ReadingProgressBuffer buffer;
    private final ReadingProgressRepository readingProgressRepository;
    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;

    public ReadingProgressFlushJob(
            ReadingProgressBuffer buffer,
            ReadingProgressRepository readingProgressRepository,
            UserRepository userRepository,
            ArticleRepository articleRepository) {
        this.buffer = buffer;
        this.readingProgressRepository = readingProgressRepository;
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void flush() {
        for (ReadingProgressBuffer.Target target : buffer.dirtyTargets()) {
            ReadingProgressBuffer.Snapshot snapshot = buffer.drain(target);
            if (snapshot.seconds() == 0 && snapshot.percent() == 0) {
                continue;
            }
            applySnapshot(target, snapshot);
        }
    }

    private void applySnapshot(ReadingProgressBuffer.Target target, ReadingProgressBuffer.Snapshot snapshot) {
        ReadingProgress progress = readingProgressRepository
                .findByUserIdAndArticleId(target.userId(), target.articleId())
                .orElseGet(() -> newProgress(target));

        progress.setSecondsSpent(progress.getSecondsSpent() + snapshot.seconds());
        progress.setLastPositionPercent(Math.max(progress.getLastPositionPercent(), snapshot.percent()));
        if (progress.getLastPositionPercent() >= ReadingProgressService.COMPLETION_THRESHOLD_PERCENT) {
            progress.setCompleted(true);
        }
        progress.setUpdatedAt(LocalDateTime.now());
        readingProgressRepository.save(progress);
    }

    private ReadingProgress newProgress(ReadingProgressBuffer.Target target) {
        ReadingProgress progress = new ReadingProgress();
        progress.setUser(userRepository.getReferenceById(target.userId()));
        progress.setArticle(articleRepository.getReferenceById(target.articleId()));
        return progress;
    }
}
