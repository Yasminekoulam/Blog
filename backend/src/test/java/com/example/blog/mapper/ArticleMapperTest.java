package com.example.blog.mapper;

import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ArticleMapperTest {

    private final ArticleMapper mapper = new ArticleMapper();

    @Test
    void toResponseIncludesFullContentAndRelations() {
        Article article = buildArticle();

        var response = mapper.toResponse(article);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.content()).isEqualTo("full body");
        assertThat(response.authorUsername()).isEqualTo("alice");
        assertThat(response.categoryName()).isEqualTo("Travel");
        assertThat(response.tagNames()).containsExactly("oracle");
        assertThat(response.seriesId()).isEqualTo(9L);
        assertThat(response.status()).isEqualTo(ArticleStatus.PUBLISHED);
    }

    @Test
    void toSummaryOmitsContent() {
        Article article = buildArticle();

        var summary = mapper.toSummary(article);

        assertThat(summary.id()).isEqualTo(1L);
        assertThat(summary.excerpt()).isEqualTo("short excerpt");
        assertThat(summary.authorUsername()).isEqualTo("alice");
    }

    @Test
    void handlesNullCategoryAndSeries() {
        Article article = buildArticle();
        article.setCategory(null);
        article.setSeries(null);

        var response = mapper.toResponse(article);

        assertThat(response.categoryId()).isNull();
        assertThat(response.categoryName()).isNull();
        assertThat(response.seriesId()).isNull();
    }

    private Article buildArticle() {
        User author = new User();
        author.setId(2L);
        author.setUsername("alice");

        Category category = new Category();
        category.setId(3L);
        category.setName("Travel");

        Tag tag = new Tag();
        tag.setId(4L);
        tag.setName("oracle");

        Series series = new Series();
        series.setId(9L);

        Article article = new Article();
        article.setId(1L);
        article.setTitle("My Title");
        article.setSlug("my-title");
        article.setExcerpt("short excerpt");
        article.setContent("full body");
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setAuthor(author);
        article.setCategory(category);
        article.setTags(Set.of(tag));
        article.setSeries(series);
        return article;
    }
}
