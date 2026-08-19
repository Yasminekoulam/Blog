package com.example.blog.service;

import com.example.blog.dto.ReadingProgressHeartbeatRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.model.Article;
import com.example.blog.model.ReadingProgress;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.ReadingProgressRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReadingProgressServiceTest {

    @Mock private ReadingProgressRepository readingProgressRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;
    @Mock private ReadingProgressBuffer buffer;

    private ReadingProgressService service;

    @BeforeEach
    void setUp() {
        service = new ReadingProgressService(readingProgressRepository, articleRepository, userRepository, buffer);
    }

    @Test
    void recordHeartbeatRejectsUnpublishedArticle() {
        Article draft = new Article();
        draft.setId(9L);
        draft.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.recordHeartbeat(9L, "alice", new ReadingProgressHeartbeatRequest(10, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void recordHeartbeatDelegatesToBuffer() {
        Article article = new Article();
        article.setId(9L);
        article.setStatus(ArticleStatus.PUBLISHED);
        User user = new User();
        user.setId(1L);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        service.recordHeartbeat(9L, "alice", new ReadingProgressHeartbeatRequest(10, 20));

        verify(buffer).recordHeartbeat(1L, 9L, 10, 20);
    }

    @Test
    void getMineMergesPersistedAndPendingValues() {
        User user = new User();
        user.setId(1L);
        ReadingProgress persisted = new ReadingProgress();
        persisted.setSecondsSpent(100);
        persisted.setLastPositionPercent(40);
        persisted.setCompleted(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(readingProgressRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.of(persisted));
        when(buffer.readPending(1L, 9L)).thenReturn(new ReadingProgressBuffer.Snapshot(15, 55));

        var response = service.getMine(9L, "alice");

        assertThat(response.secondsSpent()).isEqualTo(115);
        assertThat(response.lastPositionPercent()).isEqualTo(55);
        assertThat(response.completed()).isFalse();
    }

    @Test
    void getMineReportsCompletedWhenPendingCrossesThreshold() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(readingProgressRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.empty());
        when(buffer.readPending(1L, 9L)).thenReturn(new ReadingProgressBuffer.Snapshot(30, 95));

        var response = service.getMine(9L, "alice");

        assertThat(response.completed()).isTrue();
    }
}
