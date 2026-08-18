package com.example.blog.service;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CategoryRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
class ArticleServiceTest {

    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private TagRepository tagRepository;
    @Mock private SeriesRepository seriesRepository;
    @Mock private ArticleMapper articleMapper;

    private ArticleService service;

    @BeforeEach
    void setUp() {
        service = new ArticleService(
                articleRepository, userRepository, categoryRepository, tagRepository, seriesRepository, articleMapper);
    }

    @Test
    void listPublishedDelegatesToRepositoryWithPublishedStatus() {
        Page<Article> page = new PageImpl<>(List.of(new Article()));
        when(articleRepository.findByStatus(eq(ArticleStatus.PUBLISHED), any())).thenReturn(page);
        when(articleMapper.toSummary(any())).thenReturn(null);

        service.listPublished(PageRequest.of(0, 10));

        verify(articleRepository).findByStatus(ArticleStatus.PUBLISHED, PageRequest.of(0, 10));
    }

    @Test
    void createGeneratesSlugAndAssignsCallerAsAuthor() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(articleRepository.existsBySlug("hello-world")).thenReturn(false);
        when(articleMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new ArticleCreateRequest("Hello World", "body", null, null, null, null, null));

        verify(articleRepository).save(argThat(article ->
                article.getSlug().equals("hello-world")
                        && article.getAuthor() == author
                        && article.getStatus() == ArticleStatus.DRAFT));
    }

    @Test
    void createAttachesCategoryWhenProvided() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        Category category = new Category();
        category.setId(7L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(articleRepository.existsBySlug(any())).thenReturn(false);
        when(articleMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new ArticleCreateRequest("Title", null, null, null, 7L, null, null));

        verify(articleRepository).save(argThat(article -> article.getCategory() == category));
    }

    @Test
    void createRejectsUnknownCategory() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(
                "alice", new ArticleCreateRequest("Title", null, null, null, 99L, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(articleRepository, never()).save(any());
    }

    @Test
    void getByIdReturnsPublishedArticleToAnonymousCaller() {
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        service.getById(1L, anonymous);

        verify(articleMapper).toResponse(article);
    }

    @Test
    void getByIdHidesDraftFromAnonymousCaller() {
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        assertThatThrownBy(() -> service.getById(1L, anonymous))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getByIdHidesDraftFromNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        stranger.setRole(Role.AUTHOR);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));
        Authentication authentication = new UsernamePasswordAuthenticationToken("mallory", null, List.of());

        assertThatThrownBy(() -> service.getById(1L, authentication))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getByIdShowsDraftToOwner() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        owner.setRole(Role.AUTHOR);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        service.getById(1L, authentication);

        verify(articleMapper).toResponse(article);
    }

    @Test
    void getByIdShowsDraftToAdmin() {
        User owner = new User();
        owner.setId(1L);
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("root");
        admin.setRole(Role.ADMIN);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication authentication = new UsernamePasswordAuthenticationToken("root", null, List.of());

        service.getById(1L, authentication);

        verify(articleMapper).toResponse(article);
    }

    @Test
    void updateAppliesOnlyProvidedFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setTitle("Old title");
        article.setContent("Old content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.update(1L, "alice", new com.example.blog.dto.ArticleUpdateRequest(
                "New title", null, null, null, null, null, null, null));

        assertThat(article.getTitle()).isEqualTo("New title");
        assertThat(article.getContent()).isEqualTo("Old content");
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.update(1L, "mallory", new com.example.blog.dto.ArticleUpdateRequest(
                "x", null, null, null, null, null, null, null)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void updateRejectsTrashedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.update(1L, "alice", new com.example.blog.dto.ArticleUpdateRequest(
                "x", null, null, null, null, null, null, null)))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishSetsPublishedAtOnFirstPublish() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setContent("real content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.publish(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getPublishedAt()).isNotNull();
    }

    @Test
    void publishRejectsBlankContent() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setContent("   ");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.publish(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishRejectsFromTrash() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        article.setContent("real content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.publish(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishDoesNotResetPublishedAtOnRepublish() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        var originalPublishedAt = java.time.LocalDateTime.now().minusDays(5);
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PRIVATE);
        article.setContent("real content");
        article.setPublishedAt(originalPublishedAt);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.publish(1L, "alice");

        assertThat(article.getPublishedAt()).isEqualTo(originalPublishedAt);
    }

    @Test
    void makePrivateFromPublished() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.makePrivate(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PRIVATE);
    }

    @Test
    void makePrivateRejectsFromTrash() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.makePrivate(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void trashStoresPreviousStatusAndStampsTrashedAt() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.trash(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.TRASH);
        assertThat(article.getPreviousStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getTrashedAt()).isNotNull();
    }

    @Test
    void trashAllowsAdminOnAnotherAuthorsArticle() {
        User owner = new User();
        owner.setId(1L);
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("root");
        admin.setRole(Role.ADMIN);
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.trash(1L, "root");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.TRASH);
    }

    @Test
    void trashRejectsNonOwnerNonAdmin() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.trash(1L, "mallory"))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void restoreReturnsToPreviousStatusAndClearsTrashFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        article.setPreviousStatus(ArticleStatus.PUBLISHED);
        article.setTrashedAt(java.time.LocalDateTime.now());
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.restore(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getPreviousStatus()).isNull();
        assertThat(article.getTrashedAt()).isNull();
    }

    @Test
    void restoreRejectsNonTrashedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.restore(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }
}
