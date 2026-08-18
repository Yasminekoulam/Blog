package com.example.blog.exception;

import com.example.blog.model.enums.ArticleStatus;

public class InvalidArticleStatusTransitionException extends RuntimeException {

    public InvalidArticleStatusTransitionException(ArticleStatus from, ArticleStatus to) {
        super("Cannot transition article from " + from + " to " + to);
    }

    public InvalidArticleStatusTransitionException(String message) {
        super(message);
    }
}
