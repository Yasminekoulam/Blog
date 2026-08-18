package com.example.blog.service;

import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.model.Article;
import com.example.blog.model.Like;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.LikeRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    @Mock private LikeRepository likeRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;

    private LikeService service;

    @BeforeEach
    void setUp() {
        service = new LikeService(likeRepository, articleRepository, userRepository);
    }

    @Test
    void likeRejectsUnpublishedArticle() {
        Article draft = new Article();
        draft.setId(9L);
        draft.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.like(9L, "alice"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void likeIsIdempotent() {
        Article published = new Article();
        published.setId(9L);
        published.setStatus(ArticleStatus.PUBLISHED);
        User user = new User();
        user.setId(1L);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(published));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(likeRepository.existsByUserIdAndArticleId(1L, 9L)).thenReturn(true);

        service.like(9L, "alice");

        verify(likeRepository, never()).save(any());
    }

    @Test
    void likeCreatesWhenNotAlreadyLiked() {
        Article published = new Article();
        published.setId(9L);
        published.setStatus(ArticleStatus.PUBLISHED);
        User user = new User();
        user.setId(1L);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(published));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(likeRepository.existsByUserIdAndArticleId(1L, 9L)).thenReturn(false);

        service.like(9L, "alice");

        verify(likeRepository).save(argThat(like -> like.getUser() == user && like.getArticle() == published));
    }

    @Test
    void unlikeIsIdempotentWhenNotLiked() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(likeRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.empty());

        service.unlike(9L, "alice");

        verify(likeRepository, never()).delete(any());
    }

    @Test
    void unlikeRemovesExistingLike() {
        User user = new User();
        user.setId(1L);
        Like like = new Like();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(likeRepository.findByUserIdAndArticleId(1L, 9L)).thenReturn(Optional.of(like));

        service.unlike(9L, "alice");

        verify(likeRepository).delete(like);
    }

    @Test
    void getSummaryReportsFalseForAnonymousCaller() {
        when(articleRepository.existsById(9L)).thenReturn(true);
        when(likeRepository.countByArticleId(9L)).thenReturn(3L);
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        var summary = service.getSummary(9L, anonymous);

        assertThat(summary.count()).isEqualTo(3L);
        assertThat(summary.likedByCaller()).isFalse();
    }

    @Test
    void getSummaryReportsTrueWhenCallerHasLiked() {
        when(articleRepository.existsById(9L)).thenReturn(true);
        when(likeRepository.countByArticleId(9L)).thenReturn(3L);
        User user = new User();
        user.setId(1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(likeRepository.existsByUserIdAndArticleId(1L, 9L)).thenReturn(true);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        var summary = service.getSummary(9L, authentication);

        assertThat(summary.likedByCaller()).isTrue();
    }
}
