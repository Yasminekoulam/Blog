package com.exemple.blog.service;

import com.exemple.blog.model.Article;
import com.exemple.blog.model.User;
import com.exemple.blog.repository.ArticleRepository;
import com.exemple.blog.repository.UserRepository;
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
                .orElseThrow(() -> new RuntimeException("Article introuvable avec l'id " + id));
    }

    public Article createArticle(Article article) {
        // Temporaire : on assigne l'utilisateur test comme auteur.
        // À l'étape 4, ce sera l'utilisateur réellement connecté.
        User author = userRepository.findById(1L)
                .orElseThrow(() -> new RuntimeException("Utilisateur test introuvable (étape A)."));
        article.setAuthor(author);
        return articleRepository.save(article);
    }

    public void deleteArticle(Long id) {
        articleRepository.deleteById(id);
    }
}