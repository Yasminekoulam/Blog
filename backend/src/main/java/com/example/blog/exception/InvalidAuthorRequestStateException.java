package com.example.blog.exception;

import com.example.blog.model.enums.AuthorRequestStatus;

public class InvalidAuthorRequestStateException extends RuntimeException {
    public InvalidAuthorRequestStateException(Long requestId, AuthorRequestStatus status) {
        super("Author request " + requestId + " is not pending (current status: " + status + ")");
    }
}
