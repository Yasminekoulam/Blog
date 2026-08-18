package com.example.blog.service;

import com.example.blog.dto.CommentCreateRequest;
import com.example.blog.exception.CommentsDisabledException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Comment;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CommentRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock private CommentRepository commentRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CommentMapper commentMapper;

    private CommentService service;

    @BeforeEach
    void setUp() {
        service = new CommentService(commentRepository, articleRepository, userRepository, commentMapper);
    }

    @Test
    void createRejectsUnpublishedArticle() {
        Article draft = new Article();
        draft.setId(9L);
        draft.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.create(9L, "alice", new CommentCreateRequest("Nice post")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(commentRepository, never()).save(any());
    }

    @Test
    void createRejectsWhenCommentsDisabled() {
        Article article = new Article();
        article.setId(9L);
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setCommentsEnabled(false);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(article));

        assertThatThrownBy(() -> service.create(9L, "alice", new CommentCreateRequest("Nice post")))
                .isInstanceOf(CommentsDisabledException.class);
        verify(commentRepository, never()).save(any());
    }

    @Test
    void createSavesCommentAuthoredByCaller() {
        Article article = new Article();
        article.setId(9L);
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setCommentsEnabled(true);
        User author = new User();
        author.setId(1L);
        when(articleRepository.findById(9L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(commentMapper.toResponse(any())).thenReturn(null);

        service.create(9L, "alice", new CommentCreateRequest("Nice post"));

        verify(commentRepository).save(argThat(comment ->
                comment.getContent().equals("Nice post") && comment.getAuthor() == author && comment.getArticle() == article));
    }

    @Test
    void deleteRejectsNonOwnerNonAdmin() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        stranger.setRole(Role.READER);
        Comment comment = new Comment();
        comment.setId(3L);
        comment.setAuthor(owner);
        when(commentRepository.findById(3L)).thenReturn(Optional.of(comment));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.delete(3L, "mallory"))
                .isInstanceOf(AccessDeniedException.class);
        verify(commentRepository, never()).delete(any());
    }

    @Test
    void deleteAllowsAdmin() {
        User owner = new User();
        owner.setId(1L);
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("root");
        admin.setRole(Role.ADMIN);
        Comment comment = new Comment();
        comment.setId(3L);
        comment.setAuthor(owner);
        when(commentRepository.findById(3L)).thenReturn(Optional.of(comment));
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));

        service.delete(3L, "root");

        verify(commentRepository).delete(comment);
    }
}
