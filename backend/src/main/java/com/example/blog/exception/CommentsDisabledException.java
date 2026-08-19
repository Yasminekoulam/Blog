package com.example.blog.exception;

public class CommentsDisabledException extends RuntimeException {
    public CommentsDisabledException() {
        super("Comments are disabled on this article");
    }
}
