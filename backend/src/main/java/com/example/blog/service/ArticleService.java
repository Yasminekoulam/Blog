package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.User;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ArticleService {

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private UserRepository userRepository;

    public List<Article> getAllArticles() {
        return articleRepository.findAll();
    }

    public Article getArticleById(Long id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Article not found with id " + id));
    }

    public Article createArticle(Article article) {
        // Temporary: assigns the test user as the author.
        // At step 4, this will be the actually authenticated user.
        User author = userRepository.findById(1L)
                .orElseThrow(() -> new RuntimeException("Test user not found (step A)."));
        article.setAuthor(author);
        return articleRepository.save(article);
    }

    public void deleteArticle(Long id) {
        articleRepository.deleteById(id);
    }
}