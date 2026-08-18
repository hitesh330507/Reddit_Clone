package com.redditclone.community.exception;

public class CommunityAlreadyExistsException extends RuntimeException {
    public CommunityAlreadyExistsException(String message) {
        super(message);
    }
}
