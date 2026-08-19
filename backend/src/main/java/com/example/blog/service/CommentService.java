package com.example.blog.service;

import com.example.blog.dto.CommentCreateRequest;
import com.example.blog.dto.CommentResponse;
import com.example.blog.exception.CommentsDisabledException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Comment;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CommentRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final CommentMapper commentMapper;

    public CommentService(
            CommentRepository commentRepository,
            ArticleRepository articleRepository,
            UserRepository userRepository,
            CommentMapper commentMapper) {
        this.commentRepository = commentRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.commentMapper = commentMapper;
    }

    @Transactional
    public CommentResponse create(Long articleId, String username, CommentCreateRequest request) {
        Article article = findPublishedArticleOrThrow(articleId);
        if (!article.isCommentsEnabled()) {
            throw new CommentsDisabledException();
        }
        User author = findUserOrThrow(username);

        Comment comment = new Comment();
        comment.setContent(request.content());
        comment.setArticle(article);
        comment.setAuthor(author);

        commentRepository.save(comment);
        return commentMapper.toResponse(comment);
    }

    public Page<CommentResponse> list(Long articleId, Pageable pageable) {
        Article article = findPublishedArticleOrThrow(articleId);
        return commentRepository.findByArticleId(article.getId(), pageable)
                .map(commentMapper::toResponse);
    }

    @Transactional
    public void delete(Long commentId, String username) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
        User requester = findUserOrThrow(username);
        if (requester.getRole() != Role.ADMIN && !comment.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this comment");
        }
        commentRepository.delete(comment);
    }

    private Article findPublishedArticleOrThrow(Long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + articleId));
        if (article.getStatus() != ArticleStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Article not found: " + articleId);
        }
        return article;
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }
}
