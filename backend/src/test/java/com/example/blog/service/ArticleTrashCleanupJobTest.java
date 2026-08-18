package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArticleTrashCleanupJobTest {

    @Mock private ArticleRepository articleRepository;

    private ArticleTrashCleanupJob job;

    @BeforeEach
    void setUp() {
        job = new ArticleTrashCleanupJob(articleRepository);
    }

    @Test
    void deletesArticlesTrashedOverThirtyDaysAgo() {
        Article expired = new Article();
        expired.setId(1L);
        when(articleRepository.findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), any()))
                .thenReturn(List.of(expired));

        job.purgeExpiredTrash();

        verify(articleRepository).deleteAll(List.of(expired));
    }

    @Test
    void queriesWithThirtyDayCutoff() {
        when(articleRepository.findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), any()))
                .thenReturn(List.of());
        ArgumentCaptor<LocalDateTime> cutoffCaptor = ArgumentCaptor.forClass(LocalDateTime.class);

        LocalDateTime before = LocalDateTime.now().minusDays(30);
        job.purgeExpiredTrash();
        LocalDateTime after = LocalDateTime.now().minusDays(30);

        verify(articleRepository).findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), cutoffCaptor.capture());
        assertThat(cutoffCaptor.getValue()).isBetween(before.minusSeconds(2), after.plusSeconds(2));
    }
}
