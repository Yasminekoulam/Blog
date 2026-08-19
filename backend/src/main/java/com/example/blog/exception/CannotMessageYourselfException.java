package com.example.blog.exception;

public class CannotMessageYourselfException extends RuntimeException {
    public CannotMessageYourselfException() {
        super("You cannot start a conversation with yourself");
    }
}
