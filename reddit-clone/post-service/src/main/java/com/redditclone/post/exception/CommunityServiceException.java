package com.redditclone.post.exception;

public class CommunityServiceException extends RuntimeException {
    public CommunityServiceException(String message) {
        super(message);
    }

    public CommunityServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
