package com.example.blog.repository;

import com.example.blog.model.Like;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LikeRepository extends JpaRepository<Like, Long> {

    Optional<Like> findByUserIdAndArticleId(Long userId, Long articleId);

    long countByArticleId(Long articleId);

    boolean existsByUserIdAndArticleId(Long userId, Long articleId);
}
