package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.ReadingProgress;
import com.example.blog.model.User;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.ReadingProgressRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReadingProgressFlushJobTest {

    @Mock private ReadingProgressBuffer buffer;
    @Mock private ReadingProgressRepository readingProgressRepository;
    @Mock private UserRepository userRepository;
    @Mock private ArticleRepository articleRepository;

    private ReadingProgressFlushJob job;

    @BeforeEach
    void setUp() {
        job = new ReadingProgressFlushJob(buffer, readingProgressRepository, userRepository, articleRepository);
    }

    @Test
    void flushSkipsTargetsWithEmptySnapshot() {
        var target = new ReadingProgressBuffer.Target(1L, 9L);
        when(buffer.dirtyTargets()).thenReturn(List.of(target));
        when(buffer.drain(target)).thenReturn(new ReadingProgressBuffer.Snapshot(0, 0));

        job.flush();

        verify(readingProgressRepository, never()).save(any());
    }

    @Test
    void flushCreatesNewRowWhenNoneExists() {
        var target = new ReadingProgressBuffer.Target(1L, 9L);
        when(buffer.dirtyTargets()).thenReturn(List.of(target));
        when(buffer.drain(target)).thenReturn(new ReadingProgressBuffer.Snapshot(30, 50));
        when(readingProgressRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(1L)).thenReturn(new User());
        when(articleRepository.getReferenceById(9L)).thenReturn(new Article());

        job.flush();

        verify(readingProgressRepository).save(argThat(progress ->
                progress.getSecondsSpent() == 30 && progress.getLastPositionPercent() == 50 && !progress.isCompleted()));
    }

    @Test
    void flushAccumulatesOntoExistingRowAndTakesMaxPercent() {
        var target = new ReadingProgressBuffer.Target(1L, 9L);
        ReadingProgress existing = new ReadingProgress();
        existing.setSecondsSpent(100);
        existing.setLastPositionPercent(60);
        when(buffer.dirtyTargets()).thenReturn(List.of(target));
        when(buffer.drain(target)).thenReturn(new ReadingProgressBuffer.Snapshot(20, 45));
        when(readingProgressRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.of(existing));

        job.flush();

        assertThat(existing.getSecondsSpent()).isEqualTo(120);
        assertThat(existing.getLastPositionPercent()).isEqualTo(60);
        verify(readingProgressRepository).save(existing);
    }

    @Test
    void flushMarksCompletedWhenThresholdCrossed() {
        var target = new ReadingProgressBuffer.Target(1L, 9L);
        ReadingProgress existing = new ReadingProgress();
        existing.setSecondsSpent(50);
        existing.setLastPositionPercent(70);
        when(buffer.dirtyTargets()).thenReturn(List.of(target));
        when(buffer.drain(target)).thenReturn(new ReadingProgressBuffer.Snapshot(10, 95));
        when(readingProgressRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.of(existing));

        job.flush();

        assertThat(existing.isCompleted()).isTrue();
    }
}
