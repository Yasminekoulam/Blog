package com.example.blog.exception;

public class CollectionNameAlreadyExistsException extends RuntimeException {
    public CollectionNameAlreadyExistsException(String name) {
        super("You already have a collection named '" + name + "'");
    }
}
