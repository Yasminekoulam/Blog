package com.example.blog.exception;

public class DefaultCollectionNotDeletableException extends RuntimeException {
    public DefaultCollectionNotDeletableException() {
        super("The default Favorites collection cannot be deleted");
    }
}
