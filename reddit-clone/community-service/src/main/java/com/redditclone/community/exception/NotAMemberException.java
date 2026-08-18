package com.redditclone.community.exception;

public class NotAMemberException extends RuntimeException {
    public NotAMemberException(String message) {
        super(message);
    }
}
