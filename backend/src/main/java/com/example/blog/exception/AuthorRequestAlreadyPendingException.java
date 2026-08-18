package com.example.blog.exception;

public class AuthorRequestAlreadyPendingException extends RuntimeException {
    public AuthorRequestAlreadyPendingException() {
        super("You already have a pending author request");
    }
}
