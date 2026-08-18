package com.redditclone.post.exception;

public class NotCommunityMemberException extends RuntimeException {
    public NotCommunityMemberException(String message) {
        super(message);
    }
}
