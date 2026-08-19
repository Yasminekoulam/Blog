package com.example.blog.repository;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    Page<Article> findByStatus(ArticleStatus status, Pageable pageable);

    Page<Article> findByAuthorId(Long authorId, Pageable pageable);

    Page<Article> findByAuthorIdAndStatus(Long authorId, ArticleStatus status, Pageable pageable);

    List<Article> findByStatusAndTrashedAtBefore(ArticleStatus status, LocalDateTime cutoff);

    boolean existsBySlug(String slug);
}
