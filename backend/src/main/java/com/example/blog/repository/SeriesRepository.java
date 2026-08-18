package com.example.blog.repository;

import com.example.blog.model.Series;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    Page<Series> findByAuthorId(Long authorId, Pageable pageable);

    boolean existsBySlug(String slug);
}
