package com.example.blog.exception;

import com.example.blog.model.enums.ArticleStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsConflictExceptionTo409() {
        ProblemDetail problem = handler.handleConflict(new UsernameAlreadyExistsException("alice"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getDetail()).contains("alice");
    }

    @Test
    void mapsInvalidCredentialsTo401() {
        ProblemDetail problem = handler.handleUnauthorized(new InvalidCredentialsException());

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void mapsResourceNotFoundTo404() {
        ProblemDetail problem = handler.handleNotFound(new ResourceNotFoundException("Article 5 not found"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo("Article 5 not found");
    }

    @Test
    void mapsAccessDeniedTo403() {
        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("denied"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    @Test
    void handleConflictMapsInvalidArticleStatusTransitionTo409() {
        ProblemDetail problem = handler.handleConflict(
                new InvalidArticleStatusTransitionException(ArticleStatus.TRASH, ArticleStatus.PUBLISHED));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getDetail()).contains("TRASH").contains("PUBLISHED");
    }

    @Test
    void handleConflictMapsCollectionNameAlreadyExistsTo409() {
        ProblemDetail problem = handler.handleConflict(new CollectionNameAlreadyExistsException("Favorites"));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getDetail()).contains("Favorites");
    }

    @Test
    void handleConflictMapsDefaultCollectionNotDeletableTo409() {
        ProblemDetail problem = handler.handleConflict(new DefaultCollectionNotDeletableException());

        assertThat(problem.getStatus()).isEqualTo(409);
    }

    @Test
    void handleConflictMapsCommentsDisabledTo409() {
        ProblemDetail problem = handler.handleConflict(new CommentsDisabledException());

        assertThat(problem.getStatus()).isEqualTo(409);
    }

    @Test
    void handleConflictMapsCannotMessageYourselfTo409() {
        ProblemDetail problem = handler.handleConflict(new CannotMessageYourselfException());

        assertThat(problem.getStatus()).isEqualTo(409);
    }
}
