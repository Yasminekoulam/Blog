package com.example.blog.repository;

import com.example.blog.model.ArticleCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleCollectionRepository extends JpaRepository<ArticleCollection, Long> {

    Page<ArticleCollection> findByUserId(Long userId, Pageable pageable);

    boolean existsByUserIdAndName(Long userId, String name);
}
