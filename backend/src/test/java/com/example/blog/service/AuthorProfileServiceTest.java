package com.example.blog.service;

import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private SeriesRepository seriesRepository;
    @Mock private ArticleMapper articleMapper;
    @Mock private SeriesMapper seriesMapper;

    private AuthorProfileService service;

    @BeforeEach
    void setUp() {
        service = new AuthorProfileService(
                userRepository, articleRepository, seriesRepository, articleMapper, seriesMapper);
    }

    @Test
    void getProfileRejectsUnknownUsername() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile("ghost"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getProfileRejectsNonAuthorRole() {
        User reader = new User();
        reader.setUsername("bob");
        reader.setRole(Role.READER);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(reader));

        assertThatThrownBy(() -> service.getProfile("bob"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getProfileReturnsAuthorFields() {
        User author = new User();
        author.setUsername("alice");
        author.setRole(Role.AUTHOR);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));

        assertThat(service.getProfile("alice")).isNotNull();
    }

    @Test
    void listArticlesDelegatesToArticleRepositoryForAuthor() {
        User author = new User();
        author.setId(5L);
        author.setUsername("alice");
        author.setRole(Role.AUTHOR);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        Page<com.example.blog.model.Article> page = new PageImpl<>(List.of());
        when(articleRepository.findByAuthorIdAndStatus(eq(5L), eq(ArticleStatus.PUBLISHED), any()))
                .thenReturn(page);

        service.listArticles("alice", PageRequest.of(0, 10));

        verify(articleRepository).findByAuthorIdAndStatus(5L, ArticleStatus.PUBLISHED, PageRequest.of(0, 10));
    }
}
