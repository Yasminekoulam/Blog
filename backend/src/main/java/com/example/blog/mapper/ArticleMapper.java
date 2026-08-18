package com.example.blog.mapper;

import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ArticleMapper {

    public ArticleResponse toResponse(Article article) {
        return new ArticleResponse(
                article.getId(),
                article.getTitle(),
                article.getSlug(),
                article.getExcerpt(),
                article.getContent(),
                article.getCoverImageUrl(),
                article.getStatus(),
                article.isCommentsEnabled(),
                article.getAuthor().getId(),
                article.getAuthor().getUsername(),
                categoryId(article.getCategory()),
                categoryName(article.getCategory()),
                tagNames(article),
                seriesId(article.getSeries()),
                article.getPublishedAt(),
                article.getCreatedAt(),
                article.getUpdatedAt());
    }

    public ArticleSummaryResponse toSummary(Article article) {
        return new ArticleSummaryResponse(
                article.getId(),
                article.getTitle(),
                article.getSlug(),
                article.getExcerpt(),
                article.getCoverImageUrl(),
                article.getStatus(),
                article.getAuthor().getId(),
                article.getAuthor().getUsername(),
                categoryId(article.getCategory()),
                categoryName(article.getCategory()),
                tagNames(article),
                seriesId(article.getSeries()),
                article.getPublishedAt(),
                article.getCreatedAt());
    }

    private Long categoryId(Category category) {
        return category == null ? null : category.getId();
    }

    private String categoryName(Category category) {
        return category == null ? null : category.getName();
    }

    private Long seriesId(Series series) {
        return series == null ? null : series.getId();
    }

    private Set<String> tagNames(Article article) {
        return article.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
    }
}
