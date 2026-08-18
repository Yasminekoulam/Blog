package com.example.blog.service;

import com.example.blog.dto.CollectionCreateRequest;
import com.example.blog.dto.CollectionUpdateRequest;
import com.example.blog.exception.CollectionNameAlreadyExistsException;
import com.example.blog.exception.DefaultCollectionNotDeletableException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CollectionMapper;
import com.example.blog.model.Article;
import com.example.blog.model.ArticleCollection;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleCollectionRepository;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CollectionServiceTest {

    @Mock private ArticleCollectionRepository collectionRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CollectionMapper collectionMapper;
    @Mock private ArticleMapper articleMapper;

    private CollectionService service;

    @BeforeEach
    void setUp() {
        service = new CollectionService(
                collectionRepository, articleRepository, userRepository, collectionMapper, articleMapper);
    }

    @Test
    void createRejectsDuplicateName() {
        User owner = new User();
        owner.setId(1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(collectionRepository.existsByUserIdAndName(1L, "Reading List")).thenReturn(true);

        assertThatThrownBy(() -> service.create("alice", new CollectionCreateRequest("Reading List")))
                .isInstanceOf(CollectionNameAlreadyExistsException.class);
        verify(collectionRepository, never()).save(any());
    }

    @Test
    void createSavesOwnedByCaller() {
        User owner = new User();
        owner.setId(1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(collectionRepository.existsByUserIdAndName(1L, "Reading List")).thenReturn(false);
        when(collectionMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new CollectionCreateRequest("Reading List"));

        verify(collectionRepository).save(argThat(c ->
                c.getName().equals("Reading List") && c.getUser() == owner && !c.isDefault()));
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        ArticleCollection collection = new ArticleCollection();
        collection.setId(5L);
        collection.setUser(owner);
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(collection));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.update(5L, "mallory", new CollectionUpdateRequest("New name")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deleteRejectsDefaultCollection() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        ArticleCollection collection = new ArticleCollection();
        collection.setId(5L);
        collection.setUser(owner);
        collection.setDefault(true);
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(collection));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.delete(5L, "alice"))
                .isInstanceOf(DefaultCollectionNotDeletableException.class);
        verify(collectionRepository, never()).delete(any());
    }

    @Test
    void deleteRemovesNonDefaultCollection() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        ArticleCollection collection = new ArticleCollection();
        collection.setId(5L);
        collection.setUser(owner);
        collection.setDefault(false);
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(collection));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        service.delete(5L, "alice");

        verify(collectionRepository).delete(collection);
    }

    @Test
    void addArticleRejectsUnpublishedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        ArticleCollection collection = new ArticleCollection();
        collection.setId(5L);
        collection.setUser(owner);
        Article draft = new Article();
        draft.setId(9L);
        draft.setStatus(ArticleStatus.DRAFT);
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(collection));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleRepository.findById(9L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.addArticle(5L, 9L, "alice"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(collectionRepository, never()).save(any());
    }

    @Test
    void addArticleAttachesPublishedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        ArticleCollection collection = new ArticleCollection();
        collection.setId(5L);
        collection.setUser(owner);
        Article published = new Article();
        published.setId(9L);
        published.setStatus(ArticleStatus.PUBLISHED);
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(collection));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleRepository.findById(9L)).thenReturn(Optional.of(published));

        service.addArticle(5L, 9L, "alice");

        assertThat(collection.getArticles()).contains(published);
    }
}
